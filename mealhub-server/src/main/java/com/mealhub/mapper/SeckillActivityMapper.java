package com.mealhub.mapper;

import com.github.pagehelper.Page;
import com.mealhub.dto.SeckillPageQueryDTO;
import com.mealhub.entity.SeckillActivity;
import com.mealhub.vo.SeckillActivityVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SeckillActivityMapper {

    /**
     * 新增秒杀活动
     */
    void insert(SeckillActivity activity);

    /**
     * 更新秒杀活动
     */
    void update(SeckillActivity activity);

    /**
     * 根据编号查询秒杀活动
     */
    @Select("select * from seckill_activity where id = #{id}")
    SeckillActivity getById(Long id);

    /**
     * 根据优惠券编号查询秒杀活动
     */
    @Select("select * from seckill_activity where coupon_id = #{couponId}")
    SeckillActivity getByCouponId(Long couponId);

    /**
     * 分页查询秒杀活动
     */
    Page<SeckillActivityVO> pageQuery(SeckillPageQueryDTO query);

    /**
     * 根据编号查询秒杀活动详情
     */
    SeckillActivityVO getVOById(Long id);

    /**
     * 查询所有进行中的秒杀活动
     */
    List<SeckillActivityVO> listActive(@Param("now") LocalDateTime now);

    /**
     * 更新秒杀活动状态
     */
    @Update("update seckill_activity set status = #{status}, update_time = now(), update_user = #{updateUser} " +
            "where id = #{id}")
    int updateStatus(@Param("id") Long id,
                     @Param("status") Integer status,
                     @Param("updateUser") Long updateUser);

    /**
     * MySQL 侧最终扣库存：仅在进行中、未超卖且活动时间内扣减。
     */
    @Update("update seckill_activity set available_stock = available_stock - 1, update_time = now() " +
            "where id = #{id} and status = 1 and available_stock > 0 " +
            "and #{now} between start_time and end_time")
    int decrementStock(@Param("id") Long id, @Param("now") LocalDateTime now);
}
