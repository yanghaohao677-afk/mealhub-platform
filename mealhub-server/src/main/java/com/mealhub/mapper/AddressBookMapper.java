package com.mealhub.mapper;

import com.mealhub.entity.AddressBook;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface AddressBookMapper {

    /**
     * 新增地址
     */
    void insert(AddressBook addressBook);

    /**
     * 查询当前登录用户的所有地址
     */
    @Select("select * from address_book where user_id = #{userId}")
    List<AddressBook> list(Long userId);

    /**
     * 查询默认地址
     */
    @Select("select * from address_book where user_id = #{currentId} and is_default = 1")
    AddressBook getDefault(Long currentId);

    /**
     * 根据id修改地址
     * @param addressBook
     */
    int update(AddressBook addressBook);

    /**
     * 根据id删除地址
     */
    @Delete("delete from address_book where id = #{id} and user_id = #{userId}")
    int delete(@Param("id") Long id, @Param("userId") Long userId);

    /**
     * 根据id查询地址
     */
    @Select("select * from address_book where id = #{id} and user_id = #{userId}")
    AddressBook getById(@Param("id") Long id, @Param("userId") Long userId);

    /**
     * 取消默认地址
     */
    @Update("update address_book set is_default = 0 where user_id = #{currentId}")
    void cancelDefault(Long currentId);
}
