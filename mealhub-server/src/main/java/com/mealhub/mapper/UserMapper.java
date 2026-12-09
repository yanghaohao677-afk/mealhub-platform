package com.mealhub.mapper;

import com.mealhub.dto.UserPageQueryDTO;
import com.mealhub.entity.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserMapper {

    /**
     * 根据openid查询用户
     * @param openid
     * @return
     */
    @Select("select * from user where openid = #{openid}")
    User getByOpenId(String openid);

    /**
     * 根据用户 id 查询；C 端拦截器和 B 端用户管理共用。
     *
     * @param id 用户 id
     * @return 用户，不存在返回 null
     */
    @Select("select * from user where id = #{id}")
    User getById(Long id);

    /**
     * B 端用户分页查询。
     *
     * @param query 手机号、状态、分页参数
     * @return 当前页用户
     */
    List<User> pageQuery(UserPageQueryDTO query);

    /**
     * 拉黑用户：仅当当前状态为正常时更新，避免重复操作。
     *
     * @param id         用户 id
     * @param reason     拉黑原因
     * @param operatorId 执行拉黑的员工 id
     * @return 受影响行数，1 表示成功
     */
    int updateBlacklist(@Param("id") Long id,
                        @Param("reason") String reason,
                        @Param("operatorId") Long operatorId);

    /**
     * 解除拉黑：仅当当前状态为已拉黑时更新，避免重复操作。
     *
     * @param id 用户 id
     * @return 受影响行数，1 表示成功
     */
    int updateUnblacklist(@Param("id") Long id);

    /**
     * 新增用户
     * @param user
     */
    void insert(User user);
}
