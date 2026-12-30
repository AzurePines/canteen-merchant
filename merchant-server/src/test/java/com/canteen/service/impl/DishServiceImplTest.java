package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.constant.StatusConstant;
import com.canteen.entity.Dish;
import com.canteen.exception.DeletionNotAllowedException;
import com.canteen.mapper.DishFlavorsMapper;
import com.canteen.mapper.DishMapper;
import com.canteen.mapper.SetmealDishMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DishServiceImplTest {

    @Mock
    private DishMapper dishMapper;
    @Mock
    private DishFlavorsMapper dishFlavorsMapper;
    @Mock
    private SetmealDishMapper setmealDishMapper;
    @Mock
    private RedisTemplate redisTemplate;

    @InjectMocks
    private DishServiceImpl dishService;

    @Test
    void deleteBatch_shouldAllowDeleteWhenDishStatusIsNull() {
        Dish dish = Dish.builder().id(1L).status(null).build();
        when(dishMapper.getById(1L)).thenReturn(dish);
        when(setmealDishMapper.getSetmealIdsByDishIds(anyList())).thenReturn(Collections.emptyList());

        assertDoesNotThrow(() -> dishService.deleteBatch(Collections.singletonList(1L)));

        verify(dishMapper).deleteByIds(Collections.singletonList(1L));
        verify(dishFlavorsMapper).deleteByDishIds(Collections.singletonList(1L));
    }

    @Test
    void deleteBatch_shouldSkipStatusCheckWhenDishNotFound() {
        when(dishMapper.getById(2L)).thenReturn(null);
        when(setmealDishMapper.getSetmealIdsByDishIds(anyList())).thenReturn(Collections.emptyList());

        assertDoesNotThrow(() -> dishService.deleteBatch(Collections.singletonList(2L)));

        verify(dishMapper).deleteByIds(Collections.singletonList(2L));
    }

    @Test
    void deleteBatch_shouldRejectOnSaleDish() {
        Dish dish = Dish.builder().id(3L).status(StatusConstant.ENABLE).build();
        when(dishMapper.getById(3L)).thenReturn(dish);

        DeletionNotAllowedException ex = assertThrows(DeletionNotAllowedException.class,
                () -> dishService.deleteBatch(Collections.singletonList(3L)));

        assertEquals(MessageConstant.DISH_ON_SALE, ex.getMessage());
        verify(dishMapper, never()).deleteByIds(anyList());
        verify(dishFlavorsMapper, never()).deleteByDishIds(anyList());
    }

    @Test
    void deleteBatch_shouldDeleteDisabledDish() {
        List<Long> ids = Collections.singletonList(4L);
        Dish dish = Dish.builder().id(4L).status(StatusConstant.DISABLE).build();
        when(dishMapper.getById(4L)).thenReturn(dish);
        when(setmealDishMapper.getSetmealIdsByDishIds(ids)).thenReturn(Collections.emptyList());

        dishService.deleteBatch(ids);

        verify(dishMapper).deleteByIds(ids);
        verify(dishFlavorsMapper).deleteByDishIds(ids);
    }

    @Test
    void deleteBatch_shouldRejectDishRelatedBySetmeal() {
        List<Long> ids = Collections.singletonList(5L);
        Dish dish = Dish.builder().id(5L).status(StatusConstant.DISABLE).build();
        when(dishMapper.getById(5L)).thenReturn(dish);
        when(setmealDishMapper.getSetmealIdsByDishIds(ids)).thenReturn(Collections.singletonList(100L));

        DeletionNotAllowedException ex = assertThrows(DeletionNotAllowedException.class,
                () -> dishService.deleteBatch(ids));

        assertEquals(MessageConstant.DISH_BE_RELATED_BY_SETMEAL, ex.getMessage());
        verify(dishMapper, never()).deleteByIds(anyList());
        verify(dishFlavorsMapper, never()).deleteByDishIds(anyList());
    }
}
