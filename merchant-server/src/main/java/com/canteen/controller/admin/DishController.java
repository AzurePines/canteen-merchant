package com.canteen.controller.admin;

import com.canteen.annotation.OperationLog;
import com.canteen.dto.DishDTO;
import com.canteen.dto.DishPageQueryDTO;

import com.canteen.entity.Dish;
import com.canteen.result.PageResult;
import com.canteen.result.Result;
import com.canteen.service.DishService;
import com.canteen.vo.DishVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/admin/dish")
@Api(tags = "菜品相关接口")
@Slf4j
public class DishController {
    @Autowired
    private DishService dishService;
    /**
     * 新增菜品
     * @param dishDTO
     * @return
     */
    @PostMapping()
    @ApiOperation("新增菜品")
    @OperationLog("新增菜品")
    public Result add(@Valid @RequestBody DishDTO dishDTO) {
        log.info("新增菜品{}",dishDTO);
        dishService.saveWithFlavor(dishDTO);
        //清除该分类的redis缓存
        dishService.clearDishCache(dishDTO.getCategoryId());
        return Result.success();
    }

    /**
     * 菜品分类查询
     * @param dishPageQueryDTO
     * @return
     */
    @GetMapping("/page")
    @ApiOperation("菜品分页查询")
    public Result<PageResult> page(DishPageQueryDTO dishPageQueryDTO) {
        PageResult pageResult = dishService.pageQuery(dishPageQueryDTO);
        return Result.success(pageResult);
    }

    /**
     * 菜品批量删除
     * @param ids
     * @return
     */
    @DeleteMapping()
    @ApiOperation("菜品批量删除")
    @OperationLog("批量删除菜品")
    public Result delete(@RequestParam List<Long> ids) {
        log.info("菜品批量删除:{}",ids);
        dishService.deleteBatch(ids);
        //删除所有redis缓存
        dishService.clearAllDishCache();
        return Result.success();
    }

    /**
     * 根据id查询菜品
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    @ApiOperation("根据id查询菜品")
    public Result<DishVO> getById(@PathVariable Long id) {
        log.info("根据id查询菜品:{}",id);
        DishVO dishVo = dishService.getByIdWithFlavor(id);
        return Result.success(dishVo);
    }

    /**
     * 根据id修改菜品信息和口味
     * @param dishDTO
     * @return
     */
    @PutMapping()
    @ApiOperation("修改菜品")
    @OperationLog("修改菜品")
    public Result update(@Valid @RequestBody DishDTO dishDTO) {
        dishService.updateWithFlavor(dishDTO);
        //删除所有redis缓存
        dishService.clearAllDishCache();
        return Result.success();
    }

    /**
     * 根据分类id查询菜品
     * @param categoryId
     * @return
     */
    @GetMapping("/list")
    @ApiOperation("根据分类id查询菜品")
    public Result<List<Dish>> list(Long categoryId) {
        //根据传入的菜品id进行查询并获取到一个Dish的集合
        List<Dish> list = dishService.list(categoryId);
        return Result.success(list);
    }

    /**
     * 菜品起售、停售
     * @param status
     * @param id
     * @return
     */
    @PostMapping("/status/{status}")
    @ApiOperation("菜品起售、停售")
    @OperationLog("菜品起售停售")
    public Result updateStatus(@PathVariable Integer status,Long id) {
        log.info("菜品起售、停售: {}",status,id);
        dishService.startOrStop(status,id);
        //删除所有redis缓存
        dishService.clearAllDishCache();
        return Result.success();
    }
}
