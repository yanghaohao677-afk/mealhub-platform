package com.mealhub.constant;

/**
 * 信息提示常量类
 */
public class MessageConstant {

    public static final String PASSWORD_ERROR = "密码错误";
    public static final String ACCOUNT_NOT_FOUND = "账号不存在";
    public static final String ACCOUNT_LOCKED = "账号被锁定";
    public static final String ACCOUNT_REPEAT = "账号已存在，请重新输入";
    public static final String UNKNOWN_ERROR = "未知错误";
    public static final String USER_NOT_LOGIN = "用户未登录";
    public static final String CATEGORY_NOT_FOUND = "当前分类不存在";
    public static final String CATEGORY_BE_RELATED_BY_SETMEAL = "当前分类关联了套餐,不能删除";
    public static final String CATEGORY_BE_RELATED_BY_DISH = "当前分类关联了菜品,不能删除";
    public static final String SHOPPING_CART_IS_NULL = "购物车数据为空，不能下单";
    public static final String ADDRESS_BOOK_IS_NULL = "用户地址为空，不能下单";
    public static final String LOGIN_FAILED = "登录失败";
    public static final String UPLOAD_FAILED = "文件上传失败";
    public static final String SETMEAL_ENABLE_FAILED = "套餐内包含未启售菜品，无法启售";
    public static final String PASSWORD_EDIT_FAILED = "密码修改失败";
    public static final String DISH_ON_SALE = "起售中的菜品不能删除";
    public static final String SETMEAL_ON_SALE = "起售中的套餐不能删除";
    public static final String DISH_BE_RELATED_BY_SETMEAL = "当前菜品关联了套餐,不能删除";
    public static final String ORDER_STATUS_ERROR = "订单状态错误";
    public static final String ORDER_NOT_FOUND = "订单不存在";
    public static final String CANNOT_DISABLE_CURRENT_ACCOUNT = "当前账号正在使用，不能被禁用";
    public static final String STATUS_INVALID = "状态无效";
    public static final String DISH_NOT_FOUND = "菜品不存在";
    public static final String SETMEAL_NAME_ALREADY_EXISTS = "当前套餐名称已经存在";
    public static final String SETMEAL_NOT_BIND_DISH = "当前套餐未关联菜品";
    public static final String SETMEAL_NOT_FOUND = "套餐不存在";
    public static final String SHOPPING_CART_NOT_FOUND = "购物车数据不存在";
    public static final String SHOPPING_CART_PARAM_ERROR = "加入购物车参数错误";
    public static final String DISH_NOT_ON_SALE = "菜品已下架";
    public static final String SETMEAL_NOT_ON_SALE = "套餐已停售";
    public static final Integer ALL_TYPE = 0;
    public static final String ADDRESS_NOT_FOUND = "地址不存在";
    public static final String ORDER_USER_ERROR = "不是当前用户对应的订单";
    public static final String ADDRESS_PARSE_FAILED = "地址解析失败";
    public static final String DELIVERY_ROUTE_PLANNING_FAILED = "配送路线规划失败";
    public static final String OUT_OF_DELIVERY_RANGE = "超出配送范围";
    public static final String URGE_ORDER_FAILED = "订单10分钟内不允许催单";
    public static final String SHOPPING_CART_CHANGED = "购物车数据已改变，请重新选择";
    public static final String UPLOAD_FILE_EMPTY = "上传文件为空";
    public static final String UPLOAD_FILE_TYPE_ERROR = "上传文件类型错误";
    public static final String USER_NOT_FOUND = "用户不存在";
    public static final String USER_BLACKLISTED = "用户已被拉黑";
    public static final String USER_ALREADY_BLACKLISTED = "用户已被拉黑，请勿重复操作";
    public static final String USER_NOT_BLACKLISTED = "用户未被拉黑";
    public static final String USER_ID_INVALID = "用户id不合法";
    public static final String BLACKLIST_REASON_REQUIRED = "拉黑原因不能为空";
    public static final String BLACKLIST_REASON_TOO_LONG = "拉黑原因不能超过255个字符";
    public static final String USER_STATUS_INVALID = "用户状态不合法";
    public static final String NO_PERMISSION = "无权限操作，仅管理员可执行";
    public static final String PHONE_INVALID = "手机号格式不正确";
    public static final String SMS_CODE_SEND_TOO_FREQUENT = "验证码发送过于频繁，请稍后再试";
    public static final String SMS_CODE_DAILY_LIMIT = "今日验证码发送次数已达上限";
    public static final String SMS_CODE_INVALID = "验证码错误或已过期";
    public static final String SMS_CODE_ATTEMPT_LIMIT = "验证码错误次数过多，请稍后再试";
    public static final String SMS_CODE_SEND_FAILED = "短信发送失败，请稍后重试";
    public static final String SMS_SERVICE_UNAVAILABLE = "短信服务暂不可用，请联系管理员";
    public static final String SMS_LOGIN_FAILED = "手机号或验证码错误";
    public static final String COUPON_NOT_FOUND = "优惠券不存在";
    public static final String COUPON_NOT_AVAILABLE = "优惠券不可领取或已领完";
    public static final String COUPON_ALREADY_CLAIMED = "您已领取过该优惠券";
    public static final String COUPON_SOLD_OUT = "优惠券已领完";
    public static final String COUPON_NOT_STARTED = "优惠券尚未到使用时间";
    public static final String COUPON_EXPIRED = "优惠券已过期";
    public static final String COUPON_NOT_OWNED = "优惠券不存在或不属于当前用户";
    public static final String COUPON_ALREADY_USED = "优惠券已被使用";
    public static final String COUPON_THRESHOLD_NOT_MET = "订单金额未达到优惠券使用门槛";
    public static final String COUPON_INVALID = "优惠券参数不合法";
    public static final String COUPON_TIME_INVALID = "优惠券领取或使用时间不合法";
    public static final String COUPON_STATUS_INVALID = "优惠券状态不合法";
}
