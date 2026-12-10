package com.mealhub.service;

import com.mealhub.dto.EmployeeDTO;
import com.mealhub.dto.EmployeeLoginDTO;
import com.mealhub.dto.EmployeePageQueryDTO;
import com.mealhub.dto.PasswordEditDTO;
import com.mealhub.entity.Employee;
import com.mealhub.result.PageResult;

public interface EmployeeService {

    /**
     * 员工登录
     * @param employeeLoginDTO
     * @return
     */
    Employee login(EmployeeLoginDTO employeeLoginDTO);

    /**
     * 发送 B 端员工短信验证码。
     * 手机号不存在或员工被禁用时不发送、不创建账号，但接口仍返回统一成功响应。
     *
     * @param phone 员工手机号
     */
    void sendLoginCode(String phone);

    /**
     * 使用手机号和验证码登录，返回员工实体供 Controller 复用现有 JWT 生成逻辑。
     *
     * @param phone 员工手机号
     * @param code  验证码
     * @return 登录员工
     */
    Employee loginByCode(String phone, String code);

    /**
     * 新增员工
     * @param employeeDTO
     */
    void addEmployee(EmployeeDTO employeeDTO);

    /**
     * 修改密码
     * @param passwordEditDTO
     */
    void editPassword(PasswordEditDTO passwordEditDTO);

    /**
     * 员工分页查询
     * @param employeePageQueryDTO
     * @return
     */
    PageResult pageQuery(EmployeePageQueryDTO employeePageQueryDTO);

    /**
     * 启用禁用员工账号
     * @param status
     * @param id
     */
    void updateStatus(int status, Long id);

    /**
     * 根据id查询员工
     * @param id
     * @return
     */
    Employee getEmployeeById(Long id);

    /**
     * 修改员工信息
     * @param employeeDTO
     */
    void updateEmployee(EmployeeDTO employeeDTO);
}
