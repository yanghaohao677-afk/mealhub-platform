package com.mealhub.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.mealhub.annotation.AutoFill;
import com.mealhub.constant.MessageConstant;
import com.mealhub.constant.StatusConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.dto.EmployeeDTO;
import com.mealhub.dto.EmployeeLoginDTO;
import com.mealhub.dto.EmployeePageQueryDTO;
import com.mealhub.dto.PasswordEditDTO;
import com.mealhub.entity.Employee;
import com.mealhub.enumeration.OperationType;
import com.mealhub.exception.AccountLockedException;
import com.mealhub.exception.AccountNotFoundException;
import com.mealhub.exception.BaseException;
import com.mealhub.exception.PasswordErrorException;
import com.mealhub.exception.UsernameExistException;
import com.mealhub.mapper.EmployeeMapper;
import com.mealhub.result.PageResult;
import com.mealhub.service.EmployeeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.time.LocalDateTime;

import static com.mealhub.constant.PasswordConstant.DEFAULT_PASSWORD;

@Service
@Slf4j
public class EmployeeServiceImpl implements EmployeeService {

    @Autowired
    private EmployeeMapper employeeMapper;
    @Autowired
    private SmsCodeService smsCodeService;

    /**
     * 员工登录
     *
     * @param employeeLoginDTO
     * @return
     */
    @Override
    public Employee login(EmployeeLoginDTO employeeLoginDTO) {
        String username = employeeLoginDTO.getUsername();
        String password = employeeLoginDTO.getPassword();

        //1、根据用户名查询数据库中的数据
        Employee employee = employeeMapper.getByUsername(username);

        //2、处理各种异常情况（用户名不存在、密码不对、账号被锁定）
        if (employee == null) {
            //账号不存在
            throw new AccountNotFoundException(MessageConstant.ACCOUNT_NOT_FOUND);
        }

        //密码比对
        password = DigestUtils.md5DigestAsHex(password.getBytes());
        if (!password.equals(employee.getPassword())) {
            //密码错误
            throw new PasswordErrorException(MessageConstant.PASSWORD_ERROR);
        }

        if (employee.getStatus().equals(StatusConstant.DISABLE)) {
            //账号被锁定
            throw new AccountLockedException(MessageConstant.ACCOUNT_LOCKED);
        }

        //3、返回实体对象
        return employee;
    }

    /**
     * 发送员工短信登录验证码。
     *
     * <p>手机号不存在或员工已禁用时不发送，也不暴露手机号是否绑定员工；
     * 真正的发送、冷却和日上限由 SmsCodeService 负责。</p>
     *
     * @param phone 员工手机号
     */
    @Override
    public void sendLoginCode(String phone) {
        if (!isValidPhone(phone)) {
            throw new BaseException(MessageConstant.PHONE_INVALID);
        }

        Employee employee = employeeMapper.getByPhone(phone);
        if (employee == null || StatusConstant.DISABLE.equals(employee.getStatus())) {
            log.warn("员工短信登录：手机号未绑定有效员工，跳过发送，phone={}", maskPhone(phone));
            // 统一返回成功，避免手机号枚举；不写入验证码、不发送短信
            return;
        }
        smsCodeService.sendCode(phone);
    }

    /**
     * 短信验证码登录：先一次性消费验证码，再查询员工并检查状态。
     * 不自动创建员工，也不查询 C 端 user 表。
     *
     * @param phone 员工手机号
     * @param code  验证码
     * @return 员工实体
     */
    @Override
    public Employee loginByCode(String phone, String code) {
        if (!isValidPhone(phone) || !isValidCode(code)) {
            throw new BaseException(MessageConstant.SMS_LOGIN_FAILED);
        }

        smsCodeService.verifyAndConsume(phone, code);

        Employee employee = employeeMapper.getByPhone(phone);
        if (employee == null || StatusConstant.DISABLE.equals(employee.getStatus())) {
            throw new BaseException(MessageConstant.SMS_LOGIN_FAILED);
        }
        return employee;
    }

    private boolean isValidPhone(String phone) {
        return phone != null && phone.matches("^1[3-9]\\d{9}$");
    }

    private boolean isValidCode(String code) {
        return code != null && code.matches("^\\d{6}$");
    }

    /**
     * 日志中只保留手机号前 3 位和后 4 位。
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 新增员工
     * @param employeeDTO
     */
    @AutoFill(value = OperationType.INSERT)
    @Override
    public void addEmployee(EmployeeDTO employeeDTO) {
        //判断用户名是否重复
        Employee existingEmployee = employeeMapper.getByUsername(employeeDTO.getUsername());
        if(existingEmployee != null)
            throw new UsernameExistException(MessageConstant.ACCOUNT_REPEAT);
        Employee employee = new Employee();
        BeanUtils.copyProperties(employeeDTO, employee);
        //设置默认密码
        employee.setPassword(DigestUtils.md5DigestAsHex(DEFAULT_PASSWORD.getBytes()));
        //设置默认状态为启用
        employee.setStatus(StatusConstant.ENABLE);
        employeeMapper.insert(employee);
    }

    /**
     * 修改密码
     * @param passwordEditDTO
     */
    @Override
    public void editPassword(PasswordEditDTO passwordEditDTO) {
        Long empId = BaseContext.getCurrentId();
        //根据员工id查询员工
        Employee employee = employeeMapper.getEmployeeById(empId);
        if (employee == null) {
            throw new AccountNotFoundException(MessageConstant.ACCOUNT_NOT_FOUND);
        }
        //比对原密码
        if (!DigestUtils.md5DigestAsHex(passwordEditDTO.getOldPassword().getBytes()).equals(employee.getPassword())) {
            throw new PasswordErrorException(MessageConstant.PASSWORD_ERROR);
        }
        //设置新密码
        employee.setPassword(DigestUtils.md5DigestAsHex(passwordEditDTO.getNewPassword().getBytes()));
        //设置修改人
        employee.setUpdateUser(empId);
        //设置修改时间
        employee.setUpdateTime(LocalDateTime.now());
        //修改密码
        employeeMapper.update(employee);
    }

    /**
     * 员工分页查询
     *
     * @param employeePageQueryDTO
     * @return
     */
    @Override
    public PageResult pageQuery(EmployeePageQueryDTO employeePageQueryDTO) {
        //开启分页
        PageHelper.startPage(employeePageQueryDTO.getPage(), employeePageQueryDTO.getPageSize());
        //执行分页查询
        Page<Employee> page = (Page<Employee>) employeeMapper.pageQuery(employeePageQueryDTO);
        //密码哈希不返回给前端（接口文档的 password 字段仅约定结构，值置空）
        page.getResult().forEach(employee -> employee.setPassword(null));
        //返回结果
        return new PageResult(page.getTotal(), page.getResult());
    }

    /**
     * 启用禁用员工账号
     * @param status
     * @param id
     */
    @Override
    public void updateStatus(int status, Long id) {
        //如果禁用的是当前登录员工，则不允许
        if ((status == StatusConstant.DISABLE && id.equals(BaseContext.getCurrentId())))
            throw new AccountNotFoundException(MessageConstant.CANNOT_DISABLE_CURRENT_ACCOUNT);
        //检验当前status值是否合法
        if(status != StatusConstant.ENABLE && status != StatusConstant.DISABLE)
            throw new AccountNotFoundException(MessageConstant.STATUS_INVALID);
        //根据id查询员工
        Employee employee = employeeMapper.getEmployeeById(id);
        if (employee == null)
            throw new AccountNotFoundException(MessageConstant.ACCOUNT_NOT_FOUND);
        //设置状态
        employee.setStatus(status);
        //设置修改人
        employee.setUpdateUser(BaseContext.getCurrentId());
        //设置修改时间
        employee.setUpdateTime(LocalDateTime.now());
        //修改状态
        employeeMapper.update(employee);
    }

    /**
     * 根据id查询员工
     * @param id
     * @return
     */
    @Override
    public Employee getEmployeeById(Long id) {
        Employee employee = employeeMapper.getEmployeeById(id);
        if(employee == null)
            throw new AccountNotFoundException(MessageConstant.ACCOUNT_NOT_FOUND);
        employee.setPassword(null);
        return employee;
    }

    /**
     * 修改员工信息
     * @param employeeDTO
     */
    @AutoFill(value = OperationType.UPDATE)
    @Override
    public void updateEmployee(EmployeeDTO employeeDTO) {
        Employee existing = employeeMapper.getEmployeeById(employeeDTO.getId());
        if (existing == null) {
            throw new AccountNotFoundException(MessageConstant.ACCOUNT_NOT_FOUND);
        }
        // 用户名改过 + 新用户名被别的员工占用
        if (!existing.getUsername().equals(employeeDTO.getUsername())
                && employeeMapper.getByUsername(employeeDTO.getUsername()) != null) {
            throw new UsernameExistException(MessageConstant.ACCOUNT_REPEAT);
        }
        Employee employee = new Employee();
        BeanUtils.copyProperties(employeeDTO, employee);
        employeeMapper.update(employee);
    }
}
