package com.mealhub.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.mealhub.component.OrderTimeoutDelayQueue;
import com.mealhub.constant.MessageConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.dto.*;
import com.mealhub.entity.*;
import com.mealhub.exception.OrderBusinessException;
import com.mealhub.exception.UserNotLoginException;
import com.mealhub.mapper.AddressBookMapper;
import com.mealhub.mapper.OrderMapper;
import com.mealhub.mapper.ShoppingCartMapper;
import com.mealhub.mapper.UserMapper;
import com.mealhub.result.PageResult;
import com.mealhub.service.CouponService;
import com.mealhub.service.OrderService;
import com.mealhub.service.ShoppingCartService;
import com.mealhub.utils.HttpClientUtil;
import com.mealhub.utils.OrderNoGenerator;
import com.mealhub.utils.WeChatPayUtil;
import com.mealhub.vo.CouponDiscountVO;
import com.mealhub.vo.OrderPaymentVO;
import com.mealhub.vo.OrderStatisticsVO;
import com.mealhub.vo.OrderSubmitVO;
import com.mealhub.vo.OrderVO;
import com.mealhub.websocket.WebSocketServer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.WebSocketMessage;

import javax.websocket.Session;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private AddressBookMapper addressBookMapper;
    @Autowired
    private ShoppingCartMapper shoppingCartMapper;
    @Autowired
    private OrderNoGenerator orderNoGenerator;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private WeChatPayUtil weChatPayUtil;
    @Autowired
    private ShoppingCartService shoppingCartService;
    @Autowired
    @org.springframework.context.annotation.Lazy
    private OrderService self;
    @Autowired
    private OrderTimeoutDelayQueue orderTimeoutDelayQueue;
    @Autowired
    private CouponService couponService;
    @Autowired
    private WebSocketServer webSocketServer;
    @Value("${mealhub.shop.address}")
    private String shopAddress;
    @Value("${mealhub.shop.max-delivery-distance}")
    private Integer maxDeliveryDistance;
    @Value("${mealhub.baidu.ak}")
    private String ak;

    //存放会话对象（并发连接/断开 + 群发遍历，必须用线程安全的 Map）
    //TODO 这里没实现
    private static Map<String, Session> map = new ConcurrentHashMap<>();


    /**
     * 用户下单
     *
     * @param ordersSubmitDTO
     * @return
     */
    @Override
    public OrderSubmitVO submitOrder(OrdersSubmitDTO ordersSubmitDTO) {
        //获取当前用户id
        Long userId = BaseContext.getCurrentId();
        //判断订单是否异常（用户地址为空，购物车为空）
        AddressBook addressBook = addressBookMapper.getById(ordersSubmitDTO.getAddressBookId(), userId);
        if(addressBook == null)
            throw new OrderBusinessException(MessageConstant.ADDRESS_BOOK_IS_NULL);

        //检查用户的收货地址是否超出配送范围
        checkOutOfRange(addressBook.getCityName() + addressBook.getDistrictName() + addressBook.getDetail());

        //购物车为空
        List<ShoppingCart> shoppingCartList = shoppingCartMapper.getByUserId(userId);
        if(shoppingCartList == null || shoppingCartList.size() == 0)
            throw new OrderBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);

        //保存订单信息
        Orders orders = new Orders();
        BeanUtils.copyProperties(ordersSubmitDTO, orders);
        orders.setId(null);
        orders.setUserId(userId);
        orders.setOrderTime(LocalDateTime.now());
        orders.setPayStatus(Orders.UN_PAID);
        orders.setStatus(Orders.PENDING_PAYMENT);
        orders.setPhone(addressBook.getPhone());
        orders.setAddress(addressBook.getProvinceName() + addressBook.getCityName()
                + addressBook.getDistrictName() + " " + addressBook.getDetail());
        orders.setConsignee(addressBook.getConsignee());
        //订单号用redis + 雪花算法生成
        String orderNumber = orderNoGenerator.generateOrderNo();
        orders.setNumber(orderNumber);

        //不能信任前端传过来的金额：先根据购物车重新计算总额（必须在 insert 之前）
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (ShoppingCart shoppingCart : shoppingCartList) {
            //小计 = 单价 × 数量，累加
            totalAmount = totalAmount.add(
                    shoppingCart.getAmount().multiply(BigDecimal.valueOf(shoppingCart.getNumber()))
            );
        }
        //加上打包费
        if (orders.getPackAmount() != null && orders.getPackAmount() > 0) {
            totalAmount = totalAmount.add(BigDecimal.valueOf(orders.getPackAmount()));
        }

        //优惠券只做金额校验和抵扣试算；真正的占用在 saveOrder 事务内条件更新
        BigDecimal originalAmount = totalAmount;
        BigDecimal discountAmount = BigDecimal.ZERO;
        Long userCouponId = ordersSubmitDTO.getUserCouponId();
        if (userCouponId != null) {
            CouponDiscountVO couponDiscount = couponService.validateForOrder(userId, userCouponId, originalAmount);
            discountAmount = couponDiscount.getDiscountAmount();
        }
        orders.setOriginalAmount(originalAmount);
        orders.setDiscountAmount(discountAmount);
        orders.setUserCouponId(userCouponId);
        orders.setAmount(originalAmount.subtract(discountAmount).max(BigDecimal.ZERO));

        //购物车内容全部加入到订单明细表（必须在 insert 之后，才能拿到 orders.getId()）
        List<OrderDetail> orderDetailList = new ArrayList<>();
        for (ShoppingCart shoppingCart : shoppingCartList) {
            OrderDetail orderDetail = new OrderDetail();
            BeanUtils.copyProperties(shoppingCart, orderDetail);
            orderDetail.setId(null);
            orderDetailList.add(orderDetail);
        }

        //拼接 VO
        //saveOrder 是事务边界，返回即代表订单已提交落库；
        //入延迟队列必须放在事务提交之后（坑1：事务内禁止远程调用，且防回滚产生幽灵任务）
        OrderSubmitVO orderSubmitVO = self.saveOrder(orders, orderDetailList, userId);
        orderTimeoutDelayQueue.add(orderSubmitVO.getId(), orders.getOrderTime());
        return orderSubmitVO;
    }

    /**
     * 订单落库（写事务边界）：插入订单 + 明细 + 清空购物车
     */
    @Transactional
    @Override
    public OrderSubmitVO saveOrder(Orders orders, List<OrderDetail> orderDetailList, Long userId) {
        //先"认领"购物车：条件删除，命中 0 行说明已被并发请求（重复下单）消费，直接拒绝
        //谁能抢到清空购物车，谁就能继续消费
        int claimed = shoppingCartMapper.deleteByUserId(userId);
        if (claimed == 0) {
            throw new OrderBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);
        }
        //TOCTOU 防护：删除行数与下单快照不一致，说明事务提交前购物车又被改动，
        //拒绝生成"明细与实删不符"的订单，让用户基于最新购物车重试
        if (claimed != orderDetailList.size()) {
            throw new OrderBusinessException(MessageConstant.SHOPPING_CART_CHANGED);
        }

        //新增订单信息（执行后 orders.getId() 被自增主键回填）
        orderMapper.insert(orders);

        //同一事务内原子占用优惠券；失败会回滚订单、明细和购物车删除
        couponService.useForOrder(userId, orders.getUserCouponId(), orders.getId());

        //拿到自增主键后回填 orderId
        orderDetailList.forEach(detail -> detail.setOrderId(orders.getId()));
        orderMapper.insertOrderDetails(orderDetailList);

        //拼接 VO
        return OrderSubmitVO.builder()
                .id(orders.getId())
                .orderNumber(orders.getNumber())
                .orderAmount(orders.getAmount())
                .originalAmount(orders.getOriginalAmount())
                .discountAmount(orders.getDiscountAmount())
                .orderTime(orders.getOrderTime())
                .build();
    }

    /**
     * 订单支付
     *
     * @param ordersPaymentDTO
     * @return
     */
    @Override
    public OrderPaymentVO payment(OrdersPaymentDTO ordersPaymentDTO) throws Exception {
        // 当前登录用户id
        Long userId = BaseContext.getCurrentId();

        //调用微信支付接口，生成预支付交易单
//        JSONObject jsonObject = weChatPayUtil.pay(
//                ordersPaymentDTO.getOrderNumber(), //商户订单号
//                new BigDecimal(0.01), //支付金额，单位 元
//                "MealHub订单", //商品描述
//                user.getOpenid() //微信用户的openid
//        );

        JSONObject jsonObject = new JSONObject();

        if (jsonObject.getString("code") != null && jsonObject.getString("code").equals("ORDERPAID")) {
            throw new OrderBusinessException("该订单已支付");
        }

        OrderPaymentVO vo = jsonObject.toJavaObject(OrderPaymentVO.class);
        vo.setPackageStr(jsonObject.getString("package"));

        return vo;
    }

    /**
     * 支付成功，修改订单状态
     *
     * @param outTradeNo
     */
    @Override
    public void paySuccess(String outTradeNo) {
        // 当前登录用户id
        Long userId = BaseContext.getCurrentId();

        // 根据订单号查询当前用户的订单
        Orders ordersDB = orderMapper.getByNumberAndUserId(outTradeNo, userId);
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        // 原子支付：仅当"待付款(1)且未支付"才翻转为"待接单(2)+已支付"，天然挡重复回调
        int affected = orderMapper.paySuccessIfMatch(ordersDB.getId(), LocalDateTime.now());
        if (affected == 0) {
            // 抢不到有两种可能，回查区分：重复回调(已支付) vs 并发取消(真冲突)
            Orders latest = orderMapper.getByNumberAndUserId(outTradeNo, userId);
            if (latest != null && Orders.PAID.equals(latest.getPayStatus())) {
                // 幂等：订单已是已支付，视为重复回调，直接返回成功，避免微信不停重试
                log.info("订单已支付，忽略重复支付回调，orderNumber={}", outTradeNo);
                return;
            }
            // 其它状态（如已被用户取消）：不能把已付款的订单强改回复款，抛错交由退款/人工流程处理
            //TODO 退款功能在mock阶段未实现，暂不处理
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        //支付成功，把订单从延迟队列移除（best-effort；即便漏删，消费端 CAS 也不会误取消已支付订单）
        orderTimeoutDelayQueue.remove(ordersDB.getId());

        //通知WebSockets实现支付成功后想B端发送来单提醒
        Map map = new HashMap();
        map.put("type", 1);
        map.put("orderId", ordersDB.getId());
        map.put("content", "订单号: " + outTradeNo);

        //发送消息
        webSocketServer.sendToAllClient(JSON.toJSONString(map));
    }

    /**
     * 历史订单查询
     *
     * @param ordersPageQueryDTO
     * @return
     */
    @Override
    public PageResult historyOrders(OrdersPageQueryDTO ordersPageQueryDTO) {
        //开启分页查询
        PageHelper.startPage(ordersPageQueryDTO.getPage(), ordersPageQueryDTO.getPageSize());
        //获得当前用户id
        //由于B / C 端订单查询共用一个SQL，所以对于用户的id是否为null进行判断
        //为防止 C 端查询越权，
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new UserNotLoginException(MessageConstant.USER_NOT_LOGIN);
        }
        ordersPageQueryDTO.setUserId(userId);
        //查询当前用户的历史订单
        Page<OrderVO> page = orderMapper.pageQuery(ordersPageQueryDTO);
        //遍历每个订单，补充订单详情
        page.getResult().forEach(orderVO -> {
            //补充订单详情
            List<OrderDetail> orderDetails = orderMapper.getOrderDetailsByOrderId(orderVO.getId());
            orderVO.setOrderDetailList(orderDetails);
        });
        return new PageResult(page.getTotal(), page.getResult());
    }

    /**
     * 查询订单详情
     *
     * @param id
     * @return
     */
    @Override
    public OrderVO orderDetail(Long id, Boolean isBusiness) {
        //查询订单信息
        OrderVO orderVO = orderMapper.getOrderById(id);
        if(orderVO == null){
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        if(!isBusiness){
            //校验订单是否属于当前登录用户，防止越权查看他人订单
            if (!orderVO.getUserId().equals(BaseContext.getCurrentId())) {
                throw new OrderBusinessException(MessageConstant.ORDER_USER_ERROR);
            }
        }
        //填充订单详情
        List<OrderDetail> orderDetails = orderMapper.getOrderDetailsByOrderId(id);
        orderVO.setOrderDetailList(orderDetails);
        return orderVO;
    }

    /**
     * 取消订单
     *
     * @param id
     */
    @Override
    public void cancelOrder(Long id, String cancelReason, boolean isBusiness) {
        //当前登录用户id
        Long userId = BaseContext.getCurrentId();
        //读取订单：仅用于"存在性"和"C端归属"校验（userId 不可变，读校验无并发风险）
        OrderVO orderVO = orderMapper.getOrderById(id);
        if (orderVO == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        //C端需校验订单归属，防止越权取消他人订单；B端为商家操作不做归属校验
        if (!isBusiness && !orderVO.getUserId().equals(userId)) {
            throw new OrderBusinessException(MessageConstant.ORDER_USER_ERROR);
        }

        /*
         * 状态白名单交给数据库 CAS 原子判定：
         * C端用户仅可取消 1待付款 2待接单；
         * B端商家仅可取消 3已接单 4派送中 5已完成（1/2 走拒单）
         */
        List<Integer> expectedStatuses = isBusiness
                ? List.of (Orders.CONFIRMED, Orders.DELIVERY_IN_PROGRESS, Orders.COMPLETED)
                : List.of (Orders.PENDING_PAYMENT, Orders.TO_BE_CONFIRMED);

        //原子取消：状态命中白名单才更新，并在同一语句内完成"已支付→退款"
        int affected = orderMapper.cancelIfMatch(id, expectedStatuses, cancelReason, LocalDateTime.now());
        if (affected == 0) {
            //状态不在白名单，或已被并发请求抢先改变（重复取消、取消与接单竞态等）
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        //订单成功取消后恢复其占用的优惠券（幂等；未过期恢复未使用，已过期标记过期）
        couponService.restoreByOrderId(id);
        //取消成功，从延迟队列移除，避免到期后再被消费一次
        orderTimeoutDelayQueue.remove(id);
    }

    /**
     * 再来一单
     *
     * @param id
     */
    @Override
    @Transactional
    public void reorder(Long id) {
        //根据id查询订单
        OrderVO orderVO = orderMapper.getOrderById(id);
        //判断订单是否存在
        if (orderVO == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        //判断订单是否属于当前用户
        if (!orderVO.getUserId().equals(BaseContext.getCurrentId())) {
            throw new OrderBusinessException(MessageConstant.ORDER_USER_ERROR);
        }
        //查询订单详情
        List<OrderDetail> orderDetails = orderMapper.getOrderDetailsByOrderId(id);
        for (OrderDetail detail : orderDetails) {
            ShoppingCartDTO dto = new ShoppingCartDTO();
            dto.setDishId(detail.getDishId());
            dto.setSetmealId(detail.getSetmealId());
            dto.setDishFlavor(detail.getDishFlavor());
            // add() 每次只 +1，需按原订单数量补足
            for (int i = 0; i < detail.getNumber(); i++) {
                shoppingCartService.add(dto);
            }
        }
    }

    /**
     * 订单搜索
     *
     * @param ordersPageQueryDTO
     * @return
     */
    @Override
    public PageResult conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO) {
        /*
         * 输入订单号/手机号进行搜索，支持模糊搜索
         * 根据订单状态进行筛选
         * 下单时间进行时间筛选
         */

        //开启分页查询
        PageHelper.startPage(ordersPageQueryDTO.getPage(), ordersPageQueryDTO.getPageSize());
        //查询订单
        Page<OrderVO> page = orderMapper.pageQuery(ordersPageQueryDTO);
        page.getResult().forEach(orderVO -> {
            //获取订单菜品详情（拼接成字符串）
            orderVO.setOrderDishes(getOrderDetailStringById(orderVO.getId()));
        });
        return new PageResult(page.getTotal(), page.getResult());
    }

    /**
     * 根据订单id将订单的菜品信息拼接成字符串
     *
     * @param id
     * @return
     */
    private String getOrderDetailStringById(Long id) {
        //查询订单菜品详情信息
        List<OrderDetail> orderDetails = orderMapper.getOrderDetailsByOrderId(id);

        //将每一订单菜品信息拼接为字符串（格式：宫保鸡丁*3；）
        List<String> orderDetailStringList = orderDetails.stream()
                .map(orderDetail -> orderDetail.getName() + "*" + orderDetail.getNumber())
                .collect(Collectors.toList());
        return String.join(";", orderDetailStringList);
    }

    /**
     * 订单统计
     *
     * @return
     */
    @Override
    public OrderStatisticsVO statistics() {
        return orderMapper.statistics();
    }

    /**
     * 接单
     *
     * @param id
     */
    @Override
    public void confirmOrder(Long id) {
        OrderVO orderVO = orderMapper.getOrderById(id);
        //判断订单是否存在
        if (orderVO == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        //原子接单：仅当"待接单(2)"才流转到"已接单(3)"，抢不到说明已被并发拒单/取消
        int affected = orderMapper.updateStatusIfMatch(id, Orders.TO_BE_CONFIRMED, Orders.CONFIRMED);
        if (affected == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 拒单
     *
     * @param ordersRejectionDTO
     */
    @Override
    public void rejectOrder(OrdersRejectionDTO ordersRejectionDTO) {
        OrderVO orderVO = orderMapper.getOrderById(ordersRejectionDTO.getId());
        //判断订单是否存在
        if (orderVO == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        //原子拒单：仅当"待接单(2)"才置为已取消+退款，抢不到说明已被并发接单
        int affected = orderMapper.rejectIfMatch(
                ordersRejectionDTO.getId(),
                ordersRejectionDTO.getRejectionReason(),
                LocalDateTime.now());
        if (affected == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        //拒单会取消已支付订单，优惠券按取消规则恢复
        couponService.restoreByOrderId(ordersRejectionDTO.getId());
    }

    /**
     * 派送订单
     */
    @Override
    public void deliveryOrder(Long id) {
        OrderVO orderVO = orderMapper.getOrderById(id);
        //判断订单是否存在
        if (orderVO == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        //原子派送：仅当"已接单(3)"才流转到"派送中(4)"，抢不到说明已被并发取消
        int affected = orderMapper.updateStatusIfMatch(id, Orders.CONFIRMED, Orders.DELIVERY_IN_PROGRESS);
        if (affected == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 完成订单
     */
    @Override
    public void completeOrder(Long id) {
        OrderVO orderVO = orderMapper.getOrderById(id);
        //判断订单是否存在
        if (orderVO == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        //原子完成：仅当"派送中(4)"才置为已完成(5)并写送达时间，抢不到说明已被并发改变
        int affected = orderMapper.completeIfMatch(id, LocalDateTime.now());
        if (affected == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 检查客户的收货地址是否超出配送范围
     * @param address
     */
    private void checkOutOfRange(String address) {
        //未配置百度地图 AK 时（本地开发/演示环境）跳过配送范围校验，否则地址解析必然失败会阻断下单链路
        if (ak == null || ak.isEmpty()) {
            log.warn("未配置 mealhub.baidu.ak，跳过配送范围校验，收货地址：{}", address);
            return;
        }

        Map map = new HashMap();
        map.put("address",shopAddress);
        map.put("output","json");
        map.put("ak",ak);

        //获取店铺的经纬度坐标
        String shopCoordinate = HttpClientUtil.doGet("https://api.map.baidu.com/geocoding/v3", map);

        JSONObject jsonObject = JSON.parseObject(shopCoordinate);
        if(jsonObject == null || !"0".equals(jsonObject.getString("status"))){
            throw new OrderBusinessException(MessageConstant.ADDRESS_PARSE_FAILED);
        }

        //数据解析
        JSONObject location = jsonObject.getJSONObject("result").getJSONObject("location");
        String lat = location.getString("lat");
        String lng = location.getString("lng");
        //店铺经纬度坐标
        String shopLngLat = lat + "," + lng;

        map.put("address",address);
        //获取用户收货地址的经纬度坐标
        String userCoordinate = HttpClientUtil.doGet("https://api.map.baidu.com/geocoding/v3", map);

        jsonObject = JSON.parseObject(userCoordinate);
        if(jsonObject == null || !"0".equals(jsonObject.getString("status"))){
            throw new OrderBusinessException(MessageConstant.ADDRESS_PARSE_FAILED);
        }

        //数据解析
        location = jsonObject.getJSONObject("result").getJSONObject("location");
        lat = location.getString("lat");
        lng = location.getString("lng");
        //用户收货地址经纬度坐标
        String userLngLat = lat + "," + lng;

        map.put("origin",shopLngLat);
        map.put("destination",userLngLat);
        map.put("steps_info","0");

        //路线规划
        String json = HttpClientUtil.doGet("https://api.map.baidu.com/directionlite/v1/driving", map);

        jsonObject = JSON.parseObject(json);
        if(jsonObject == null || !"0".equals(jsonObject.getString("status"))){
            throw new OrderBusinessException(MessageConstant.DELIVERY_ROUTE_PLANNING_FAILED);
        }

        //数据解析
        JSONObject result = jsonObject.getJSONObject("result");
        JSONArray jsonArray = (JSONArray) result.get("routes");
        if(jsonArray == null || jsonArray.isEmpty()){
            throw new OrderBusinessException(MessageConstant.DELIVERY_ROUTE_PLANNING_FAILED);
        }
        Integer distance = (Integer) ((JSONObject) jsonArray.get(0)).get("distance");
        //TODO 先用500km测试
        if(distance > maxDeliveryDistance){
            throw new OrderBusinessException(MessageConstant.OUT_OF_DELIVERY_RANGE);
        }
    }

    /**
     * 订单催单
     */
    @Override
    public void urgeOrder(Long id) {
        OrderVO orderVO = orderMapper.getOrderById(id);
        //判断订单是否存在
        if (orderVO == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        Long userId = BaseContext.getCurrentId();
        if (!orderVO.getUserId().equals(userId)) {
            throw new OrderBusinessException(MessageConstant.ORDER_USER_ERROR);
        }
        //判断订单状态是否为"未接单(2)" "已接单(3)"或"派送中(4)"
        if (!Orders.CONFIRMED.equals(orderVO.getStatus()) && !Orders.DELIVERY_IN_PROGRESS.equals(orderVO.getStatus())
                && !Orders.TO_BE_CONFIRMED.equals(orderVO.getStatus())) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        //仅下单后 10 分钟后可催单，防止刷屏轰炸商家端
        if (orderVO.getOrderTime() == null
                || orderVO.getOrderTime().plusMinutes(10).isAfter(LocalDateTime.now())) {
            throw new OrderBusinessException(MessageConstant.URGE_ORDER_FAILED);
        }
        //发送催单消息
        Map map = new HashMap();
        map.put("type", 2);
        map.put("orderId", id);
        map.put("content", "订单号" + orderVO.getNumber());
        webSocketServer.sendToAllClient(JSON.toJSONString(map));
    }
}
