package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.context.BaseContext;
import com.canteen.dto.ShoppingCartDTO;
import com.canteen.entity.Dish;
import com.canteen.entity.Setmeal;
import com.canteen.entity.ShoppingCart;
import com.canteen.exception.ShoppingCartBusinessException;
import com.canteen.mapper.DishMapper;
import com.canteen.mapper.SetmealMapper;
import com.canteen.mapper.ShoppingCartMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShoppingCartServiceImplTest {

    @Mock
    private ShoppingCartMapper shoppingCartMapper;
    @Mock
    private DishMapper dishMapper;
    @Mock
    private SetmealMapper setmealMapper;

    @InjectMocks
    private ShoppingCartServiceImpl shoppingCartService;

    @BeforeEach
    void setUp() {
        BaseContext.setCurrentId(5L);
    }

    @AfterEach
    void tearDown() {
        BaseContext.removeCurrentId();
    }

    @Test
    void subShoppingCart_shouldThrowWhenItemNotFound() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setDishId(10L);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Collections.emptyList());

        ShoppingCartBusinessException ex = assertThrows(ShoppingCartBusinessException.class,
                () -> shoppingCartService.subShoppingCart(dto));

        assertEquals(MessageConstant.SHOPPING_CART_ITEM_NOT_FOUND, ex.getMessage());
        verify(shoppingCartMapper, never()).updateNumberById(any());
        verify(shoppingCartMapper, never()).deleteById(any());
    }

    @Test
    void subShoppingCart_shouldDecreaseNumber() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setDishId(10L);
        ShoppingCart cart = new ShoppingCart();
        cart.setDishId(10L);
        cart.setNumber(3);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Collections.singletonList(cart));

        shoppingCartService.subShoppingCart(dto);

        assertEquals(2, cart.getNumber());
        verify(shoppingCartMapper).updateNumberById(cart);
        verify(shoppingCartMapper, never()).deleteById(any());
    }

    @Test
    void subShoppingCart_shouldDeleteWhenNumberIsOne() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setSetmealId(20L);
        ShoppingCart cart = new ShoppingCart();
        cart.setSetmealId(20L);
        cart.setNumber(1);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Collections.singletonList(cart));

        shoppingCartService.subShoppingCart(dto);

        verify(shoppingCartMapper).deleteById(cart);
        verify(shoppingCartMapper, never()).updateNumberById(any());
    }

    @Test
    void add_shouldInsertDishWhenOnSale() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setDishId(10L);
        Dish dish = new Dish();
        dish.setId(10L);
        dish.setName("宫保鸡丁");
        dish.setPrice(new BigDecimal("12.50"));
        dish.setImage("a.jpg");
        dish.setStatus(1);
        when(dishMapper.getById(10L)).thenReturn(dish);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Collections.emptyList());

        shoppingCartService.add(dto);

        ArgumentCaptor<ShoppingCart> captor = ArgumentCaptor.forClass(ShoppingCart.class);
        verify(shoppingCartMapper).insert(captor.capture());
        ShoppingCart saved = captor.getValue();
        assertEquals(5L, saved.getUserId());
        assertEquals("宫保鸡丁", saved.getName());
        assertEquals(0, new BigDecimal("12.50").compareTo(saved.getAmount()));
        assertEquals(1, saved.getNumber());
    }

    @Test
    void add_shouldIncreaseNumberWhenItemExists() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setDishId(10L);
        Dish dish = new Dish();
        dish.setId(10L);
        dish.setStatus(1);
        ShoppingCart cart = new ShoppingCart();
        cart.setDishId(10L);
        cart.setNumber(2);
        when(dishMapper.getById(10L)).thenReturn(dish);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Collections.singletonList(cart));

        shoppingCartService.add(dto);

        assertEquals(3, cart.getNumber());
        verify(shoppingCartMapper).updateNumberById(cart);
        verify(shoppingCartMapper, never()).insert(any());
    }

    @Test
    void add_shouldRejectWhenDishNotFound() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setDishId(10L);
        when(dishMapper.getById(10L)).thenReturn(null);

        ShoppingCartBusinessException ex = assertThrows(ShoppingCartBusinessException.class,
                () -> shoppingCartService.add(dto));

        assertEquals(MessageConstant.DISH_UNAVAILABLE, ex.getMessage());
        verify(shoppingCartMapper, never()).insert(any());
    }

    @Test
    void add_shouldRejectWhenDishOffSale() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setDishId(10L);
        Dish dish = new Dish();
        dish.setId(10L);
        dish.setStatus(0);
        when(dishMapper.getById(10L)).thenReturn(dish);

        ShoppingCartBusinessException ex = assertThrows(ShoppingCartBusinessException.class,
                () -> shoppingCartService.add(dto));

        assertEquals(MessageConstant.DISH_UNAVAILABLE, ex.getMessage());
        verify(shoppingCartMapper, never()).list(any());
    }

    @Test
    void add_shouldRejectWhenSetmealNotFound() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setSetmealId(20L);
        when(setmealMapper.getById(20L)).thenReturn(null);

        ShoppingCartBusinessException ex = assertThrows(ShoppingCartBusinessException.class,
                () -> shoppingCartService.add(dto));

        assertEquals(MessageConstant.SETMEAL_UNAVAILABLE, ex.getMessage());
        verify(shoppingCartMapper, never()).insert(any());
    }

    @Test
    void add_shouldRejectWhenSetmealOffSale() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setSetmealId(20L);
        Setmeal setmeal = new Setmeal();
        setmeal.setId(20L);
        setmeal.setStatus(0);
        when(setmealMapper.getById(20L)).thenReturn(setmeal);

        ShoppingCartBusinessException ex = assertThrows(ShoppingCartBusinessException.class,
                () -> shoppingCartService.add(dto));

        assertEquals(MessageConstant.SETMEAL_UNAVAILABLE, ex.getMessage());
        verify(shoppingCartMapper, never()).list(any());
    }

    @Test
    void add_shouldInsertSetmealWhenOnSale() {
        ShoppingCartDTO dto = new ShoppingCartDTO();
        dto.setSetmealId(20L);
        Setmeal setmeal = new Setmeal();
        setmeal.setId(20L);
        setmeal.setName("超值套餐");
        setmeal.setPrice(new BigDecimal("28.00"));
        setmeal.setImage("s.jpg");
        setmeal.setStatus(1);
        when(setmealMapper.getById(20L)).thenReturn(setmeal);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Collections.emptyList());

        shoppingCartService.add(dto);

        ArgumentCaptor<ShoppingCart> captor = ArgumentCaptor.forClass(ShoppingCart.class);
        verify(shoppingCartMapper).insert(captor.capture());
        assertEquals("超值套餐", captor.getValue().getName());
        assertEquals(0, new BigDecimal("28.00").compareTo(captor.getValue().getAmount()));
    }
}
