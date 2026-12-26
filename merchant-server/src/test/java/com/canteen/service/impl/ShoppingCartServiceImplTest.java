package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.context.BaseContext;
import com.canteen.dto.ShoppingCartDTO;
import com.canteen.entity.ShoppingCart;
import com.canteen.exception.ShoppingCartBusinessException;
import com.canteen.mapper.DishMapper;
import com.canteen.mapper.SetmealMapper;
import com.canteen.mapper.ShoppingCartMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
}
