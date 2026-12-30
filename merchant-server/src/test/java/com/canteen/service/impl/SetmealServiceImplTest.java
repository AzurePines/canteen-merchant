package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.constant.StatusConstant;
import com.canteen.entity.Dish;
import com.canteen.entity.Setmeal;
import com.canteen.exception.DeletionNotAllowedException;
import com.canteen.exception.SetmealEnableFailedException;
import com.canteen.mapper.DishMapper;
import com.canteen.mapper.SetmealDishMapper;
import com.canteen.mapper.SetmealMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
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
class SetmealServiceImplTest {

    @Mock
    private SetmealMapper setmealMapper;
    @Mock
    private SetmealDishMapper setmealDishMapper;
    @Mock
    private DishMapper dishMapper;

    @InjectMocks
    private SetmealServiceImpl setmealService;

    @Test
    void startOrStop_shouldNotUnboxNullStatus() {
        assertDoesNotThrow(() -> setmealService.startOrStop(null, 1L));

        ArgumentCaptor<Setmeal> captor = ArgumentCaptor.forClass(Setmeal.class);
        verify(setmealMapper).update(captor.capture());
        assertEquals(null, captor.getValue().getStatus());
        verify(dishMapper, never()).getBySetmealId(any());
    }

    @Test
    void startOrStop_shouldAllowEnableWhenDishStatusIsNull() {
        Dish dish = Dish.builder().id(10L).status(null).build();
        when(dishMapper.getBySetmealId(2L)).thenReturn(Collections.singletonList(dish));

        assertDoesNotThrow(() -> setmealService.startOrStop(StatusConstant.ENABLE, 2L));

        ArgumentCaptor<Setmeal> captor = ArgumentCaptor.forClass(Setmeal.class);
        verify(setmealMapper).update(captor.capture());
        assertEquals(StatusConstant.ENABLE, captor.getValue().getStatus());
    }

    @Test
    void startOrStop_shouldRejectEnableWhenDishDisabled() {
        Dish dish = Dish.builder().id(11L).status(StatusConstant.DISABLE).build();
        when(dishMapper.getBySetmealId(3L)).thenReturn(Collections.singletonList(dish));

        SetmealEnableFailedException ex = assertThrows(SetmealEnableFailedException.class,
                () -> setmealService.startOrStop(StatusConstant.ENABLE, 3L));

        assertEquals(MessageConstant.SETMEAL_ENABLE_FAILED, ex.getMessage());
        verify(setmealMapper, never()).update(any());
    }

    @Test
    void startOrStop_shouldUpdateDirectlyWhenDisable() {
        setmealService.startOrStop(StatusConstant.DISABLE, 4L);

        verify(dishMapper, never()).getBySetmealId(any());
        verify(setmealMapper).update(any(Setmeal.class));
    }

    @Test
    void deleteBatch_shouldAllowDeleteWhenStatusIsNull() {
        Setmeal setmeal = Setmeal.builder().id(5L).status(null).build();
        when(setmealMapper.getById(5L)).thenReturn(setmeal);

        assertDoesNotThrow(() -> setmealService.deleteBatch(Collections.singletonList(5L)));

        verify(setmealMapper).deleteById(5L);
        verify(setmealDishMapper).deleteBySetmealId(5L);
    }

    @Test
    void deleteBatch_shouldRejectOnSaleSetmeal() {
        Setmeal setmeal = Setmeal.builder().id(6L).status(StatusConstant.ENABLE).build();
        when(setmealMapper.getById(6L)).thenReturn(setmeal);

        DeletionNotAllowedException ex = assertThrows(DeletionNotAllowedException.class,
                () -> setmealService.deleteBatch(Collections.singletonList(6L)));

        assertEquals(MessageConstant.SETMEAL_ON_SALE, ex.getMessage());
        verify(setmealMapper, never()).deleteById(any());
        verify(setmealDishMapper, never()).deleteBySetmealId(any());
    }

    @Test
    void deleteBatch_shouldDeleteAllDisabledSetmeals() {
        List<Long> ids = Arrays.asList(7L, 8L);
        when(setmealMapper.getById(7L)).thenReturn(Setmeal.builder().id(7L).status(StatusConstant.DISABLE).build());
        when(setmealMapper.getById(8L)).thenReturn(Setmeal.builder().id(8L).status(StatusConstant.DISABLE).build());

        setmealService.deleteBatch(ids);

        verify(setmealMapper).deleteById(7L);
        verify(setmealMapper).deleteById(8L);
        verify(setmealDishMapper).deleteBySetmealId(7L);
        verify(setmealDishMapper).deleteBySetmealId(8L);
    }
}
