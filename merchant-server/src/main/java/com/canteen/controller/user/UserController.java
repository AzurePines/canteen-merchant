package com.canteen.controller.user;

import com.canteen.dto.UserLoginDTO;
import com.canteen.entity.User;
import com.canteen.properties.JwtProperties;
import com.canteen.result.Result;
import com.canteen.service.OrderService;
import com.canteen.service.UserService;
import com.canteen.utils.JwtUtil;
import com.canteen.vo.OrderVO;
import com.canteen.vo.UserLoginVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/user")
@Api(tags = "C端用户接口")
@Slf4j
public class UserController {
    @Autowired
    private UserService userService;
    @Autowired
    private JwtProperties jwtProperties;
    /**
     * 用户登录
     */
    @PostMapping("/user/login")
    @ApiOperation("微信登录")
    public Result<UserLoginVO> login(@RequestBody UserLoginDTO userLoginDTO) {
        log.info("微信登录:{}", userLoginDTO);
        //微信登录
        User user = userService.wxLogin(userLoginDTO);
        //获取jwt令牌
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        String token = JwtUtil.createJWT(jwtProperties.getUserSecretKey(),jwtProperties.getUserTtl(),claims);
        //构造userLoginVO
        UserLoginVO userLoginVO = UserLoginVO.builder()
                .id(user.getId())
                .openid(user.getOpenid())
                .token(token)
                .build();
        return Result.success(userLoginVO);
    }

    /**
     * 用户退出
     * @return
     */
    @PostMapping("/user/logout")
    @ApiOperation("用户退出")
    public Result<String> logout() {
        return Result.success();
    }
}
