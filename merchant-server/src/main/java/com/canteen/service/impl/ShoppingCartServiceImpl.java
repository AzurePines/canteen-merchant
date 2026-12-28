package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.constant.StatusConstant;
import com.canteen.context.BaseContext;
import com.canteen.dto.ShoppingCartDTO;
import com.canteen.entity.Dish;
import com.canteen.entity.Setmeal;
import com.canteen.entity.ShoppingCart;
import com.canteen.exception.ShoppingCartBusinessException;
import com.canteen.mapper.DishMapper;
import com.canteen.mapper.SetmealMapper;
import com.canteen.mapper.ShoppingCartMapper;
import com.canteen.service.DishService;
import com.canteen.service.SetmealService;
import com.canteen.service.ShoppingCartService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ShoppingCartServiceImpl implements ShoppingCartService {
    @Autowired
    private ShoppingCartMapper shoppingCartMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private SetmealMapper setmealMapper;
    /**
     * 添加购物车
     * @param shoppingCartDTO
     */
    @Override
    public void add(ShoppingCartDTO shoppingCartDTO) {
        //校验添加的菜品/套餐是否存在且起售
        Long dishId = shoppingCartDTO.getDishId();
        Long setmealId = shoppingCartDTO.getSetmealId();
        Dish dish = null;
        Setmeal setmeal = null;
        if (dishId != null) {
            dish = dishMapper.getById(dishId);
            if (dish == null || !StatusConstant.ENABLE.equals(dish.getStatus())) {
                throw new ShoppingCartBusinessException(MessageConstant.DISH_UNAVAILABLE);
            }
        } else {
            setmeal = setmealMapper.getById(setmealId);
            if (setmeal == null || !StatusConstant.ENABLE.equals(setmeal.getStatus())) {
                throw new ShoppingCartBusinessException(MessageConstant.SETMEAL_UNAVAILABLE);
            }
        }
        //判断当前加入到购物车中的商品是否存在
        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingCartDTO, shoppingCart);
        //从token里的Threadlocal中获取到用户id
        Long userId = BaseContext.getCurrentId();
        //设置用户id属性
        shoppingCart.setUserId(userId);
        List<ShoppingCart> list = shoppingCartMapper.list(shoppingCart);
        //如果存在，只需将数量加一
        if(list != null && list.size() > 0) {
            ShoppingCart cart = list.get(0);
            //将其数量加一并对数据库进行更新操作
            cart.setNumber(cart.getNumber() + 1);
            shoppingCartMapper.updateNumberById(cart);
        }else {
            //如果不存在，需要插入一条购物车数据
            //如果dishId不为空则添加的是菜品
            if (dishId != null) {
                //获取到菜品信息，设置添加各个属性
                shoppingCart.setName(dish.getName());
                shoppingCart.setAmount(dish.getPrice());
                shoppingCart.setImage(dish.getImage());
            }else {
                //dishId为空说明添加的为套餐
                shoppingCart.setName(setmeal.getName());
                shoppingCart.setAmount(setmeal.getPrice());
                shoppingCart.setImage(setmeal.getImage());
            }
            shoppingCart.setNumber(1);
            shoppingCart.setCreateTime(LocalDateTime.now());
            //插入数据
            shoppingCartMapper.insert(shoppingCart);
        }

    }

    /**
     * 查看购物车接口
     * @return
     */
    @Override
    public List<ShoppingCart> showShoppingCart() {
        //获取当前用户的id，调用数据库进行查看
        ShoppingCart shoppingCart = new ShoppingCart();
        shoppingCart.setUserId(BaseContext.getCurrentId());
        List<ShoppingCart> list = shoppingCartMapper.list(shoppingCart);
        return list;
    }

    /**
     * 清空购物车
     */
    @Override
    public void cleanShoppingCart() {
        //获取用户id清空购物车
        shoppingCartMapper.deleteByUserId(BaseContext.getCurrentId());
    }

    /**
     * 删除购物车中一个商品
     * @param shoppingCartDTO
     */
    @Override
    public void subShoppingCart(ShoppingCartDTO shoppingCartDTO) {

        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingCartDTO, shoppingCart);
        //获取用户id
        Long userId = BaseContext.getCurrentId();
        shoppingCart.setUserId(userId);
        //查询符合条件的数据
        List<ShoppingCart> list = shoppingCartMapper.list(shoppingCart);
        //本来就没有这条数据，直接提示，避免后面取第一个元素越界
        if (list == null || list.isEmpty()) {
            throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_ITEM_NOT_FOUND);
        }
        ShoppingCart cart = list.get(0);
        //判断删除的为套餐还是菜品
        if(cart.getDishId() != null){
            //查看菜品数量是否为1，为一则清除数据否则进行数量减一
            if(cart.getNumber()==1){
                shoppingCartMapper.deleteById(cart);
            }else {
                cart.setNumber(cart.getNumber() - 1);
                shoppingCartMapper.updateNumberById(cart);
            }
        }else {
            if(cart.getNumber()==1){
                shoppingCartMapper.deleteById(cart);
            }else {
                cart.setNumber(cart.getNumber() - 1);
                shoppingCartMapper.updateNumberById(cart);
            }
        }
    }
}
