package com.mealhub.service;

import com.mealhub.dto.SeckillActivityDTO;
import com.mealhub.dto.SeckillPageQueryDTO;
import com.mealhub.result.PageResult;
import com.mealhub.vo.SeckillActivityVO;

import java.util.List;

public interface SeckillService {

    /**
     * 创建秒杀活动
     */
    void create(SeckillActivityDTO dto);

    /**
     * 更新秒杀活动
     */
    void update(SeckillActivityDTO dto);

    /**
     * 分页查询秒杀活动
     */
    PageResult pageQuery(SeckillPageQueryDTO query);

    /**
     * 根据 id 获取秒杀活动
     */
    SeckillActivityVO getById(Long id);

    /**
     * 更新秒杀活动状态
     */
    void updateStatus(Integer status, Long id);

    /**
     * 把 MySQL 剩余库存同步到 Redis，作为 Redis 与数据库失配后的运维修复入口。
     */
    void syncStock(Long id);

    /**
     * 获取所有上架的秒杀活动
     */
    List<SeckillActivityVO> listActive();

    /**
     * C 端参与秒杀：Redis 原子预扣库存并防重，成功后再落 MySQL 用户券。
     */
    void participate(Long activityId);
}
