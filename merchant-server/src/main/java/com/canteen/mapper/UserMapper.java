package com.canteen.mapper;

import com.canteen.dto.DailyUserStatDTO;
import com.canteen.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface UserMapper {
    //根据openid查询用户
    @Select("select * from user where openid = #{openid}")
    User getByOpenId(String openid);

    /**
     * 插入用户
     * @param user
     */
    void insert(User user);

    /**
     * 根据id查询用户
     * @param userId
     * @return
     */
    @Select("select * from user where id = #{userid}")
    User getById(Long userId);

    /**
     * 根据动态条件统计用户数量
     * @param map
     * @return
     */
    Integer countByMap(Map map);

    /**
     * 按天统计新增用户数
     * @param begin 开始时间（含）
     * @param end 结束时间（不含）
     * @return 每天一条新增数量
     */
    List<DailyUserStatDTO> countNewUserByDay(@Param("begin") LocalDateTime begin,
                                             @Param("end") LocalDateTime end);
}
