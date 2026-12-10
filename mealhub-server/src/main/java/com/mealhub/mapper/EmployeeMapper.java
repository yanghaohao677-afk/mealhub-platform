package com.mealhub.mapper;

import com.mealhub.dto.EmployeeDTO;
import com.mealhub.dto.EmployeePageQueryDTO;
import com.mealhub.entity.Employee;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface EmployeeMapper {

    /**
     * 根据用户名查询员工
     * @param username
     * @return
     */
    @Select("select * from employee where username = #{username}")
    Employee getByUsername(String username);

    /**
     * 根据手机号查询员工，供短信验证码登录使用。
     * 手机号必须有唯一索引，避免同一手机号命中多个员工。
     *
     * @param phone 员工手机号
     * @return 员工，不存在返回 null
     */
    @Select("select * from employee where phone = #{phone}")
    Employee getByPhone(String phone);

    /**
     * 新增员工
     * @param employee
     */
    @Insert("insert into employee (username, password, name, phone, sex, id_number, status, create_time, update_time, create_user, update_user) " +
            "values (#{username}, #{password}, #{name}, #{phone}, #{sex}, #{idNumber}, #{status}, #{createTime}, #{updateTime}, #{createUser}, #{updateUser})")
    void insert(Employee employee);

    /**
     * 根据id查询员工
     * @param empId
     * @return
     */
    @Select("select * from employee where id = #{empId}")
    Employee getEmployeeById(Long empId);

    /**
     * 只读取管理员标识，供拉黑/解封前做权限校验。
     *
     * @param empId 当前登录员工 id
     * @return 1 管理员，0 普通员工；员工不存在返回 null
     */
    @Select("select is_admin from employee where id = #{empId}")
    Integer getAdminFlagById(Long empId);

    /**
     * 更新员工
     * @param employee
     */
    void update(Employee employee);

    /**
     * 员工分页查询
     * @param employeePageQueryDTO
     * @return
     */
    List<Employee> pageQuery(EmployeePageQueryDTO employeePageQueryDTO);
}
