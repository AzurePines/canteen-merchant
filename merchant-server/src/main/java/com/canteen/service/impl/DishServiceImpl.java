package com.canteen.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.canteen.constant.MessageConstant;
import com.canteen.constant.StatusConstant;
import com.canteen.dto.DishDTO;
import com.canteen.dto.DishPageQueryDTO;
import com.canteen.entity.Dish;
import com.canteen.entity.DishFlavor;
import com.canteen.exception.DeletionNotAllowedException;
import com.canteen.mapper.DishFlavorsMapper;
import com.canteen.mapper.DishMapper;
import com.canteen.mapper.SetmealDishMapper;
import com.canteen.result.PageResult;

import com.canteen.service.DishService;
import com.canteen.utils.PageParamUtil;
import com.canteen.vo.DishVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
public class DishServiceImpl implements DishService {
    /**
     * 新增菜品
     * @param dishDTO
     */
    @Autowired
    private DishMapper dishMapper;

    @Autowired
    private DishFlavorsMapper dishFlavorsMapper;

    @Autowired
    private SetmealDishMapper setmealDishMapper;

    @Autowired
    private RedisTemplate redisTemplate;
    //开启事务管理
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void saveWithFlavor(DishDTO dishDTO) {
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        //向菜品表插入1条数据
        dishMapper.insert(dish);

        //获取insert语句生成的主键值
        Long dishId = dish.getId();

        List<DishFlavor> flavors = dishDTO.getFlavors();
        if(flavors != null && flavors.size() > 0) {
            //设置dishFlavor的dishId外键
            flavors.forEach(dishFlavor -> {
                dishFlavor.setDishId(dishId);
            });
            //向口味表插入n条数据
            dishFlavorsMapper.insertBatch(flavors);
        }

    }

    /**
     * 菜品分页查询
     * @param dishPageQueryDTO
     * @return
     */
    @Override
    public PageResult pageQuery(DishPageQueryDTO dishPageQueryDTO) {
        //获取分页参数
        PageHelper.startPage(PageParamUtil.normalizePage(dishPageQueryDTO.getPage()),
                PageParamUtil.normalizePageSize(dishPageQueryDTO.getPageSize()));
        Page<DishVO> page = dishMapper.pageQuery(dishPageQueryDTO);
        return new PageResult(page.getTotal(),page.getResult());
    }

    /**
     * 菜品批量删除
     * @param ids
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Long> ids) {
        //查询数据库判断是否起售中
        for (Long id: ids){
            Dish dish = dishMapper.getById(id);
            if(dish != null && StatusConstant.ENABLE.equals(dish.getStatus())) {
                throw new DeletionNotAllowedException(MessageConstant.DISH_ON_SALE);
            }
        }
        //查询是否被套餐关联
        List<Long> setmealId = setmealDishMapper.getSetmealIdsByDishIds(ids);
        if(setmealId != null && setmealId.size() > 0) {
            throw new DeletionNotAllowedException(MessageConstant.DISH_BE_RELATED_BY_SETMEAL);
        }
        //删除菜品
//        for (Long id : ids) {
//            dishMapper.deleteById(id);
//            //删除口味表
//            dishFlavorsMapper.deleteByDishId(id);
//        }
        //根据id批量删除菜品
        dishMapper.deleteByIds(ids);
        //根据id批量删除口味
        dishFlavorsMapper.deleteByDishIds(ids);
    }

    /**
     * 根据id查询菜品
     * @param id
     * @return
     */
    @Override
    public DishVO getByIdWithFlavor(Long id) {
        //根据id查询菜品信息
        Dish dish = dishMapper.getById(id);
        //根据id查询菜品口味
        List<DishFlavor> dishFlavors = dishFlavorsMapper.getByDishId(id);
        //对两种属性进行封装
        DishVO dishVO = new DishVO();
        BeanUtils.copyProperties(dish, dishVO);
        dishVO.setFlavors(dishFlavors);
        return dishVO;
    }

    /**
     * 根据id修改菜品信息和口味
     * @param dishDTO
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateWithFlavor(DishDTO dishDTO) {
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        //修改前先查旧分类，用于精准清理旧分类缓存
        Dish oldDish = dishMapper.getById(dish.getId());
        //修改菜品信息
        dishMapper.updateWithFlavor(dish);
        //删除口味信息
        dishFlavorsMapper.deleteByDishId(dish.getId());
        //将传入的口味信息进行添加
        List<DishFlavor> flavors = dishDTO.getFlavors();
        if(flavors != null && flavors.size() > 0) {
            //设置dishFlavor的dishId外键
            flavors.forEach(dishFlavor -> {
                dishFlavor.setDishId(dishDTO.getId());
            });
            //向口味表插入n条数据
            dishFlavorsMapper.insertBatch(flavors);
        }
        //仅清理旧分类与新分类的菜品缓存，不影响其他分类
        Set<Long> categoryIds = new HashSet<>();
        if (oldDish != null) {
            categoryIds.add(oldDish.getCategoryId());
        }
        categoryIds.add(dishDTO.getCategoryId());
        categoryIds.forEach(this::clearDishCache);
    }

    /**
     * 根据分类id查询菜品
     *
     * @param categoryId
     * @return
     */
    @Override
    public List<Dish> list(Long categoryId) {
        //创建dish类并把categoryId属性赋值进去
        Dish dish =Dish.builder().categoryId(categoryId).status(StatusConstant.ENABLE).build();
        //返回获取到的Dish集合
        return dishMapper.list(dish);
    }

    /**
     * 菜品起售、停售
     * @param status
     * @param id
     */
    @Override
    public void startOrStop(Integer status, Long id) {
        Dish dishDB = dishMapper.getById(id);
        Dish dish = Dish.builder().status(status).id(id).build();
        dishMapper.updateWithFlavor(dish);
        //起停售只影响该菜品所属分类的缓存
        if (dishDB != null) {
            clearDishCache(dishDB.getCategoryId());
        }
    }

    /**
     * 条件查询菜品和口味
     * @param dish
     * @return
     */
    public List<DishVO> listWithFlavor(Dish dish) {
        List<Dish> dishList = dishMapper.list(dish);

        List<DishVO> dishVOList = new ArrayList<>();

        for (Dish d : dishList) {
            DishVO dishVO = new DishVO();
            BeanUtils.copyProperties(d,dishVO);

            //根据菜品id查询对应的口味
            List<DishFlavor> flavors = dishFlavorsMapper.getByDishId(d.getId());

            dishVO.setFlavors(flavors);
            dishVOList.add(dishVO);
        }

        return dishVOList;
    }

    /**
     * 清除指定分类的菜品缓存
     * @param categoryId
     */
    @Override
    public void clearDishCache(Long categoryId) {
        if (categoryId == null) {
            return;
        }
        redisTemplate.delete("dish_" + categoryId);
    }

    /**
     * 使用SCAN游标删除全部菜品缓存，避免KEYS阻塞Redis
     */
    @Override
    public void clearAllDishCache() {
        ScanOptions options = ScanOptions.scanOptions().match("dish_*").count(100).build();
        List<String> keys = new ArrayList<>();
        try (Cursor<String> cursor = redisTemplate.scan(options)) {
            while (cursor.hasNext()) {
                keys.add(cursor.next());
            }
        }
        if (!keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
}
