package com.canteen.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.canteen.constant.MessageConstant;
import com.canteen.constant.PasswordConstant;
import com.canteen.constant.StatusConstant;
import com.canteen.context.BaseContext;
import com.canteen.dto.*;
import com.canteen.entity.Employee;
import com.canteen.exception.AccountLockedException;
import com.canteen.exception.AccountNotFoundException;
import com.canteen.exception.PasswordErrorException;
import com.canteen.mapper.EmployeeMapper;
import com.canteen.result.PageResult;
import com.canteen.service.EmployeeService;
import com.canteen.utils.PageParamUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class EmployeeServiceImpl implements EmployeeService {

    private static final String LOGIN_FAIL_KEY_PREFIX = "login:fail:";
    private static final int MAX_LOGIN_FAIL_COUNT = 5;
    private static final long LOGIN_LOCK_MINUTES = 15L;

    @Autowired
    private EmployeeMapper employeeMapper;
    @Autowired
    private RedisTemplate redisTemplate;

    /**
     * 员工登录
     *
     * @param employeeLoginDTO
     * @return
     */
    public Employee login(EmployeeLoginDTO employeeLoginDTO) {
        String username = employeeLoginDTO.getUsername();
        String password = employeeLoginDTO.getPassword();
        String failKey = LOGIN_FAIL_KEY_PREFIX + username;

        //0、连续失败次数达到上限后直接拒绝，不再查询数据库
        Integer failCount = (Integer) redisTemplate.opsForValue().get(failKey);
        if (failCount != null && failCount >= MAX_LOGIN_FAIL_COUNT) {
            throw new AccountLockedException(MessageConstant.LOGIN_LOCKED);
        }

        //1、根据用户名查询数据库中的数据
        Employee employee = employeeMapper.getByUsername(username);

        //2、处理各种异常情况（用户名不存在、密码不对、账号被锁定）
        if (employee == null) {
            //账号不存在
            throw new AccountNotFoundException(MessageConstant.ACCOUNT_NOT_FOUND);
        }

        //密码比对
        //将前端传过来的密码进行MD5加密比较
        password = DigestUtils.md5DigestAsHex(password.getBytes());
        if (!password.equals(employee.getPassword())) {
            //密码错误，累加连续失败次数并重置锁定时间
            int currentFailCount = failCount == null ? 1 : failCount + 1;
            redisTemplate.opsForValue().set(failKey, currentFailCount, LOGIN_LOCK_MINUTES, TimeUnit.MINUTES);
            if (currentFailCount >= MAX_LOGIN_FAIL_COUNT) {
                throw new AccountLockedException(MessageConstant.LOGIN_LOCKED);
            }
            //密码错误
            throw new PasswordErrorException(MessageConstant.PASSWORD_ERROR);
        }

        if (employee.getStatus() == StatusConstant.DISABLE) {
            //账号被锁定
            throw new AccountLockedException(MessageConstant.ACCOUNT_LOCKED);
        }

        //登录成功，清理失败计数
        redisTemplate.delete(failKey);

        //3、返回实体对象
        return employee;
    }

    /**
     * 新增员工
     *
     * @param employeeDTO
     */
    @Override
    public void save(EmployeeDTO employeeDTO) {
        Employee employee = new Employee();
        //对象属性的拷贝
        BeanUtils.copyProperties(employeeDTO, employee);
        //设置账号的状态，默认正常状态1表示正常，0表示锁定，都用了类来包装常量
        employee.setStatus(StatusConstant.ENABLE);
        //设置初始密码，用MD5加密存储
        employee.setPassword(DigestUtils.md5DigestAsHex(PasswordConstant.DEFAULT_PASSWORD.getBytes()));
        //设置当前记录的创建时间和修改时间
        //已用AOP进行管理
//        employee.setCreateTime(LocalDateTime.now());
//        employee.setUpdateTime(LocalDateTime.now());
        //设置当前记录创建人的id和修改人id
        //已用AOP进行管理
//        employee.setCreateUser(BaseContext.getCurrentId());
//        employee.setUpdateUser(BaseContext.getCurrentId());
        employeeMapper.insert(employee);
    }

    /**
     * 分页查询
     * @param employeePageQueryDTO
     * @return
     */
    @Override
    public PageResult pageQuery(EmployeePageQueryDTO employeePageQueryDTO) {
        //开始分页
        PageHelper.startPage(PageParamUtil.normalizePage(employeePageQueryDTO.getPage()),
                PageParamUtil.normalizePageSize(employeePageQueryDTO.getPageSize()));
        Page<Employee> page = employeeMapper.pageQuery(employeePageQueryDTO);
        long total = page.getTotal();
        List<Employee> records = page.getResult();
        return new PageResult(total,records);
    }

    /**
     * 启用禁用员工账号
     * @param status
     * @param id
     */
    @Override
    public void startOrStop(Integer status, Long id) {
        Employee employee = new Employee();
        employee.setId(id);
        employee.setStatus(status);
        employeeMapper.update(employee);
    }

    /**
     * 根据id查询员工信息
     * @param id
     * @return
     */
    @Override
    public Employee getById(Long id) {
        Employee employee = employeeMapper.getById(id);
        employee.setPassword("****");
        return employee;
    }
    /**
     * 编辑员工信息
     * @param employeeDTO
     */
    @Override
    public void update(EmployeeDTO employeeDTO) {
        Employee employee = new Employee();
        BeanUtils.copyProperties(employeeDTO, employee);
//        employee.setUpdateTime(LocalDateTime.now());
//        employee.setUpdateUser(BaseContext.getCurrentId());
        employeeMapper.update(employee);
    }

    /**
     * 修改员工密码
     * @param passwordEditDTO
     */
    @Override
    public void editPassword(PasswordEditDTO passwordEditDTO) {
        //前端获取不到id用ThreadLocal获取id，创建jwt令牌时已经将id放入
        passwordEditDTO.setEmpId(BaseContext.getCurrentId());
        //根据id查询用户
        Employee employee = employeeMapper.getById(passwordEditDTO.getEmpId());
        //旧密码
        String password = passwordEditDTO.getOldPassword();
        //新密码
        String newPassword = passwordEditDTO.getNewPassword();
        //对密码进行加密搜索
        password = DigestUtils.md5DigestAsHex(password.getBytes());

        if (!password.equals(employee.getPassword())) {
            //密码错误
            throw new PasswordErrorException(MessageConstant.PASSWORD_ERROR);
        }
        //密码正确进行密码修改
        employee.setPassword(DigestUtils.md5DigestAsHex(newPassword.getBytes()));
        employeeMapper.update(employee);
    }


}
