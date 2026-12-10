package com.mealhub.controller.admin;

import com.mealhub.constant.JwtClaimsConstant;
import com.mealhub.dto.EmployeeDTO;
import com.mealhub.dto.EmployeeLoginByCodeDTO;
import com.mealhub.dto.EmployeeLoginDTO;
import com.mealhub.dto.EmployeeSendCodeDTO;
import com.mealhub.dto.EmployeePageQueryDTO;
import com.mealhub.dto.PasswordEditDTO;
import com.mealhub.entity.Employee;
import com.mealhub.properties.JwtProperties;
import com.mealhub.result.PageResult;
import com.mealhub.result.Result;
import com.mealhub.service.EmployeeService;
import com.mealhub.utils.JwtUtil;
import com.mealhub.vo.EmployeeLoginVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 员工管理
 */
@RestController
@RequestMapping("/admin/employee")
@Slf4j
@Api(tags = "员工接口")
public class EmployeeController {

    @Autowired
    private EmployeeService employeeService;
    @Autowired
    private JwtProperties jwtProperties;

    /**
     * 登录
     *
     * @param employeeLoginDTO
     * @return
     */
    @PostMapping("/login")
    @ApiOperation(value = "员工登录")
    public Result<EmployeeLoginVO> login(@RequestBody EmployeeLoginDTO employeeLoginDTO) {
        log.info("员工登录：{}", employeeLoginDTO.getUsername());

        Employee employee = employeeService.login(employeeLoginDTO);
        return Result.success(buildLoginVO(employee));
    }

    /**
     * 发送 B 端员工短信验证码。
     *
     * @param dto 手机号
     * @return 统一响应；不返回验证码本身
     */
    @PostMapping("/sendCode")
    @ApiOperation(value = "发送员工短信验证码")
    public Result<?> sendCode(@RequestBody EmployeeSendCodeDTO dto) {
        log.info("发送员工短信验证码：phone={}", dto == null ? null : maskPhone(dto.getPhone()));
        employeeService.sendLoginCode(dto == null ? null : dto.getPhone());
        return Result.success();
    }

    /**
     * 短信验证码登录，成功返回与密码登录相同结构的 JWT。
     *
     * @param dto 手机号和验证码
     * @return 登录结果
     */
    @PostMapping("/loginByCode")
    @ApiOperation(value = "员工短信验证码登录")
    public Result<EmployeeLoginVO> loginByCode(@RequestBody EmployeeLoginByCodeDTO dto) {
        log.info("员工短信验证码登录：phone={}", dto == null ? null : maskPhone(dto.getPhone()));
        Employee employee = employeeService.loginByCode(
                dto == null ? null : dto.getPhone(),
                dto == null ? null : dto.getCode()
        );
        return Result.success(buildLoginVO(employee));
    }

    /**
     * 复用密码登录的 JWT 生成逻辑，确保两种登录方式身份完全一致。
     *
     * @param employee 登录员工
     * @return 与现有登录体系兼容的返回对象
     */
    private EmployeeLoginVO buildLoginVO(Employee employee) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.EMP_ID, employee.getId());
        String token = JwtUtil.createJWT(
                jwtProperties.getAdminSecretKey(),
                jwtProperties.getAdminTtl(),
                claims);

        return EmployeeLoginVO.builder()
                .id(employee.getId())
                .userName(employee.getUsername())
                .name(employee.getName())
                .token(token)
                .build();
    }

    /**
     * 日志脱敏，避免完整手机号落盘。
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 退出
     *
     * @return
     */
    @PostMapping("/logout")
    @ApiOperation(value = "员工退出")
    public Result<String> logout() {
        return Result.success();
    }

    /**
     * 新增员工
     *
     * @param employeeDTO
     * @return
     */
    @PostMapping()
    @ApiOperation(value = "新增员工")
    public Result<?> add(@RequestBody EmployeeDTO employeeDTO) {
        log.info("新增员工：{}", employeeDTO);
        employeeService.addEmployee(employeeDTO);
        return Result.success();
    }

    /**
     * 修改密码
     */
    @PutMapping("/editPassword")
    @ApiOperation(value = "修改密码")
    public Result<?> editPassword(@RequestBody PasswordEditDTO passwordEditDTO) {
        log.info("修改密码请求");
        employeeService.editPassword(passwordEditDTO);
        return Result.success();
    }

    /**
     * 员工分页查询
     *
     * @param employeePageQueryDTO
     * @return
     */
    @GetMapping("/page")
    @ApiOperation(value = "员工分页查询")
    public Result<PageResult> pageQuery(EmployeePageQueryDTO employeePageQueryDTO) {
        log.info("员工分页查询：{}", employeePageQueryDTO);
        return Result.success(employeeService.pageQuery(employeePageQueryDTO));
    }

    /**
     * 启用禁用员工账号
     *
     * @param status
     * @param id
     */
    @PostMapping("/status/{status}")
    @ApiOperation(value = "启用禁用员工账号")
    public Result<?> updateStatus(@PathVariable Integer status, @RequestParam Long id) {
        log.info("员工启用/禁用：id={}, status={}", id, status);
        employeeService.updateStatus(status, id);
        return Result.success();
    }

    /**
     * 根据id查询员工
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    @ApiOperation(value = "根据id查询员工")
    public Result<Employee> getById(@PathVariable Long id) {
        log.info("根据id查询员工：{}", id);
        return Result.success(employeeService.getEmployeeById(id));
    }

    /**
     * 修改员工信息
     *
     * @param employeeDTO
     */
    @PutMapping()
    @ApiOperation(value = "修改员工信息")
    public Result<?> update(@RequestBody EmployeeDTO employeeDTO) {
        log.info("修改员工信息：{}", employeeDTO);
        employeeService.updateEmployee(employeeDTO);
        return Result.success();
    }
}
