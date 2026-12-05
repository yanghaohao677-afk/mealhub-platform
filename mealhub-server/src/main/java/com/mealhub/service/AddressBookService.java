package com.mealhub.service;

import com.mealhub.entity.AddressBook;

import java.util.List;

public interface AddressBookService {

    /**
     * 新增地址
     */
    void add(AddressBook addressBook);

    /**
     * 查询当前登录用户的所有地址
     * @return
     */
    List<AddressBook> list();

    /**
     * 查询默认地址
     * @return
     */
    AddressBook getDefault();

    /**
     * 根据id修改地址
     */
    void update(AddressBook addressBook);

    /**
     * 根据id删除地址
     */
    void delete(Long id);

    /**
     * 根据id查询地址
     */
    AddressBook getById(Long id);

    /**
     * 设置默认地址
     * @param id
     */
    void setDefault(Long id);
}
