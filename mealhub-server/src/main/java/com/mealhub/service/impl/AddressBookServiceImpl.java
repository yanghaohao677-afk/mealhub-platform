package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.entity.AddressBook;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.AddressBookMapper;
import com.mealhub.service.AddressBookService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AddressBookServiceImpl implements AddressBookService {

    @Autowired
    private AddressBookMapper addressBookMapper;

    /**
     * 新增地址
     */
    @Override
    public void add(AddressBook addressBook) {
        //获取当前登录用户的id
        addressBook.setUserId(BaseContext.getCurrentId());
        //设置默认地址为0，表示非默认地址
        addressBook.setIsDefault(0);
        addressBookMapper.insert(addressBook);
    }

    /**
     * 查询当前登录用户的所有地址
     * @return
     */
    @Override
    public List<AddressBook> list() {
        return addressBookMapper.list(BaseContext.getCurrentId());
    }

    /**
     * 查询默认地址
     * @return
     */
    @Override
    public AddressBook getDefault() {
        return addressBookMapper.getDefault(BaseContext.getCurrentId());
    }

    /**
     * 根据id修改地址
     */
    @Override
    public void update(AddressBook addressBook) {
        addressBook.setUserId(BaseContext.getCurrentId());
        int affected = addressBookMapper.update(addressBook);
        if (affected == 0) {
            throw new BaseException(MessageConstant.ADDRESS_NOT_FOUND);
        }
    }

    /**
     * 根据id删除地址
     */
    @Override
    public void delete(Long id) {
        int affected = addressBookMapper.delete(id, BaseContext.getCurrentId());
        if (affected == 0) {
            throw new BaseException(MessageConstant.ADDRESS_NOT_FOUND);
        }
    }

    /**
     * 根据id查询地址
     */
    @Override
    public AddressBook getById(Long id) {
        return addressBookMapper.getById(id, BaseContext.getCurrentId());
    }

    /**
     * 设置默认地址
     * @param id
     */
    @Transactional
    @Override
    public void setDefault(Long id) {
        //如果当前地址不是当前用户的地址，则返回
        if (addressBookMapper.getById(id, BaseContext.getCurrentId()) == null) {
            throw new BaseException(MessageConstant.ADDRESS_NOT_FOUND);
        }
        //先把当前用户的所有地址设置为非默认
        addressBookMapper.cancelDefault(BaseContext.getCurrentId());
        //设置当前地址为默认地址
        AddressBook addressBook = AddressBook.builder()
                .id(id)
                .userId(BaseContext.getCurrentId())
                .isDefault(1)
                .build();
        addressBookMapper.update(addressBook);
    }
}
