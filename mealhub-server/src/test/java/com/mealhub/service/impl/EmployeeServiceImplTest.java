package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.constant.StatusConstant;
import com.mealhub.dto.EmployeeLoginDTO;
import com.mealhub.entity.Employee;
import com.mealhub.exception.AccountLockedException;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.EmployeeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.DigestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * EmployeeServiceImpl 单元测试，重点锁住密码登录回归和短信登录边界。
 */
@ExtendWith(MockitoExtension.class)
class EmployeeServiceImplTest {

    private static final String PHONE = "13800000000";

    @Mock
    private EmployeeMapper employeeMapper;
    @Mock
    private SmsCodeService smsCodeService;
    @InjectMocks
    private EmployeeServiceImpl employeeService;

    private Employee activeEmployee;

    @BeforeEach
    void setUp() {
        activeEmployee = Employee.builder()
                .id(1L)
                .username("admin")
                .name("管理员")
                .phone(PHONE)
                .password(DigestUtils.md5DigestAsHex("123456".getBytes()))
                .status(StatusConstant.ENABLE)
                .build();
    }

    @Test
    void passwordLoginStillWorks() {
        when(employeeMapper.getByUsername("admin")).thenReturn(activeEmployee);
        EmployeeLoginDTO dto = new EmployeeLoginDTO();
        dto.setUsername("admin");
        dto.setPassword("123456");

        assertEquals(activeEmployee, employeeService.login(dto));
    }

    @Test
    void disabledEmployeeCannotUsePasswordLogin() {
        activeEmployee.setStatus(StatusConstant.DISABLE);
        when(employeeMapper.getByUsername("admin")).thenReturn(activeEmployee);
        EmployeeLoginDTO dto = new EmployeeLoginDTO();
        dto.setUsername("admin");
        dto.setPassword("123456");

        assertThrows(AccountLockedException.class, () -> employeeService.login(dto));
    }

    @Test
    void invalidPhoneIsRejectedBeforeSending() {
        assertThrows(BaseException.class, () -> employeeService.sendLoginCode("123"));
        verify(employeeMapper, never()).getByPhone(anyString());
    }

    @Test
    void unknownPhoneDoesNotSendCode() {
        when(employeeMapper.getByPhone(PHONE)).thenReturn(null);

        employeeService.sendLoginCode(PHONE);

        verify(smsCodeService, never()).sendCode(anyString());
    }

    @Test
    void disabledEmployeeDoesNotSendCode() {
        activeEmployee.setStatus(StatusConstant.DISABLE);
        when(employeeMapper.getByPhone(PHONE)).thenReturn(activeEmployee);

        employeeService.sendLoginCode(PHONE);

        verify(smsCodeService, never()).sendCode(anyString());
    }

    @Test
    void activeEmployeeSendsCode() {
        when(employeeMapper.getByPhone(PHONE)).thenReturn(activeEmployee);

        employeeService.sendLoginCode(PHONE);

        verify(smsCodeService).sendCode(PHONE);
    }

    @Test
    void validCodeLogsInEmployee() {
        when(smsCodeService.verifyAndConsume(PHONE, "123456")).thenReturn(true);
        when(employeeMapper.getByPhone(PHONE)).thenReturn(activeEmployee);

        assertEquals(activeEmployee, employeeService.loginByCode(PHONE, "123456"));
    }

    @Test
    void disabledEmployeeCannotLoginByCode() {
        activeEmployee.setStatus(StatusConstant.DISABLE);
        when(smsCodeService.verifyAndConsume(PHONE, "123456")).thenReturn(true);
        when(employeeMapper.getByPhone(PHONE)).thenReturn(activeEmployee);

        BaseException ex = assertThrows(BaseException.class,
                () -> employeeService.loginByCode(PHONE, "123456"));
        assertEquals(MessageConstant.SMS_LOGIN_FAILED, ex.getMessage());
    }

    @Test
    void wrongCodeIsRejected() {
        doThrow(new BaseException(MessageConstant.SMS_CODE_INVALID))
                .when(smsCodeService).verifyAndConsume(PHONE, "000000");

        assertThrows(BaseException.class, () -> employeeService.loginByCode(PHONE, "000000"));
        verify(employeeMapper, never()).getByPhone(anyString());
    }
}
