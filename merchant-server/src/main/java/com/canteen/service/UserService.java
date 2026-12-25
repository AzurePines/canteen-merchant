package com.canteen.service;

import com.canteen.dto.UserLoginDTO;
import com.canteen.entity.User;

public interface UserService {
    /**
     * 微信登录
     * @param userLoginDTO
     */
    User wxLogin(UserLoginDTO userLoginDTO);
}
