package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.constant.StatusConstant;
import com.canteen.dto.DishDTO;
import com.canteen.entity.Dish;
import com.canteen.entity.DishFlavor;
import com.canteen.exception.DeletionNotAllowedException;
import com.canteen.mapper.DishFlavorsMapper;
import com.canteen.mapper.DishMapper;
import com.canteen.mapper.SetmealDishMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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

    @Test
    void updateWithFlavor_shouldEvictOldAndNewCategoryCache() {
        DishDTO dto = new DishDTO();
        dto.setId(10L);
        dto.setCategoryId(2L);
        when(dishMapper.getById(10L)).thenReturn(Dish.builder().id(10L).categoryId(1L).build());

        dishService.updateWithFlavor(dto);

        verify(dishMapper).updateWithFlavor(any(Dish.class));
        verify(redisTemplate).delete("dish_1");
        verify(redisTemplate).delete("dish_2");
        verify(redisTemplate, times(2)).delete(anyString());
    }

    @Test
    void updateWithFlavor_shouldEvictOnceWhenCategoryUnchanged() {
        DishDTO dto = new DishDTO();
        dto.setId(11L);
        dto.setCategoryId(3L);
        when(dishMapper.getById(11L)).thenReturn(Dish.builder().id(11L).categoryId(3L).build());

        dishService.updateWithFlavor(dto);

        verify(redisTemplate, times(1)).delete("dish_3");
        verify(redisTemplate, times(1)).delete(anyString());
    }

    @Test
    void updateWithFlavor_shouldOnlyEvictNewCategoryWhenOldDishMissing() {
        DishDTO dto = new DishDTO();
        dto.setId(12L);
        dto.setCategoryId(4L);
        when(dishMapper.getById(12L)).thenReturn(null);

        dishService.updateWithFlavor(dto);

        verify(redisTemplate).delete("dish_4");
        verify(redisTemplate, times(1)).delete(anyString());
    }

    @Test
    void startOrStop_shouldEvictDishCategoryCache() {
        when(dishMapper.getById(20L)).thenReturn(Dish.builder().id(20L).categoryId(5L).status(StatusConstant.ENABLE).build());

        dishService.startOrStop(StatusConstant.DISABLE, 20L);

        verify(dishMapper).updateWithFlavor(any(Dish.class));
        verify(redisTemplate).delete("dish_5");
    }

    @Test
    void startOrStop_shouldNotEvictCacheWhenDishMissing() {
        when(dishMapper.getById(21L)).thenReturn(null);

        dishService.startOrStop(StatusConstant.ENABLE, 21L);

        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void startOrStop_shouldNotEvictCacheWhenCategoryIdIsNull() {
        when(dishMapper.getById(22L)).thenReturn(Dish.builder().id(22L).categoryId(null).build());

        dishService.startOrStop(StatusConstant.ENABLE, 22L);

        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void saveWithFlavor_shouldBackfillDishIdAndInsertFlavors() {
        DishDTO dto = new DishDTO();
        dto.setName("宫保鸡丁");
        dto.setCategoryId(1L);
        DishFlavor spicy = DishFlavor.builder().name("辣度").value("[\"不辣\",\"微辣\"]").build();
        DishFlavor salty = DishFlavor.builder().name("咸度").value("[\"少盐\",\"正常\"]").build();
        dto.setFlavors(java.util.Arrays.asList(spicy, salty));
        doAnswer(invocation -> {
            Dish dish = invocation.getArgument(0);
            dish.setId(100L);
            return null;
        }).when(dishMapper).insert(any(Dish.class));

        dishService.saveWithFlavor(dto);

        ArgumentCaptor<Dish> dishCaptor = ArgumentCaptor.forClass(Dish.class);
        verify(dishMapper).insert(dishCaptor.capture());
        assertEquals("宫保鸡丁", dishCaptor.getValue().getName());
        assertEquals(Long.valueOf(100L), spicy.getDishId());
        assertEquals(Long.valueOf(100L), salty.getDishId());
        ArgumentCaptor<List> flavorCaptor = ArgumentCaptor.forClass(List.class);
        verify(dishFlavorsMapper).insertBatch(flavorCaptor.capture());
        assertEquals(2, flavorCaptor.getValue().size());
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void updateWithFlavor_shouldDeleteOldFlavorsThenInsertNewOnes() {
        DishDTO dto = new DishDTO();
        dto.setId(30L);
        dto.setCategoryId(1L);
        DishFlavor flavor = DishFlavor.builder().name("温度").value("[\"热\",\"常温\"]").build();
        dto.setFlavors(Collections.singletonList(flavor));
        when(dishMapper.getById(30L)).thenReturn(Dish.builder().id(30L).categoryId(1L).build());

        dishService.updateWithFlavor(dto);

        assertEquals(Long.valueOf(30L), flavor.getDishId());
        InOrder inOrder = inOrder(dishMapper, dishFlavorsMapper);
        inOrder.verify(dishMapper).updateWithFlavor(any(Dish.class));
        inOrder.verify(dishFlavorsMapper).deleteByDishId(30L);
        inOrder.verify(dishFlavorsMapper).insertBatch(Collections.singletonList(flavor));
    }

    @Test
    void saveWithFlavor_shouldSkipInsertWhenFlavorsNull() {
        DishDTO dto = new DishDTO();
        dto.setName("清炒时蔬");
        dto.setCategoryId(2L);
        dto.setFlavors(null);

        dishService.saveWithFlavor(dto);

        verify(dishMapper).insert(any(Dish.class));
        verify(dishFlavorsMapper, never()).insertBatch(anyList());
    }

    @Test
    void saveWithFlavor_shouldSkipInsertWhenFlavorsEmpty() {
        DishDTO dto = new DishDTO();
        dto.setName("白米饭");
        dto.setCategoryId(2L);
        dto.setFlavors(Collections.emptyList());

        dishService.saveWithFlavor(dto);

        verify(dishMapper).insert(any(Dish.class));
        verify(dishFlavorsMapper, never()).insertBatch(anyList());
    }

    @Test
    void updateWithFlavor_shouldStillDeleteOldFlavorsWhenNewFlavorsEmpty() {
        DishDTO dto = new DishDTO();
        dto.setId(31L);
        dto.setCategoryId(2L);
        dto.setFlavors(Collections.emptyList());
        when(dishMapper.getById(31L)).thenReturn(Dish.builder().id(31L).categoryId(2L).build());

        dishService.updateWithFlavor(dto);

        verify(dishMapper).updateWithFlavor(any(Dish.class));
        verify(dishFlavorsMapper).deleteByDishId(31L);
        verify(dishFlavorsMapper, never()).insertBatch(anyList());
        verify(redisTemplate).delete("dish_2");
    }
}
