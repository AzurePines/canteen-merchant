package com.canteen.controller.admin;

import com.canteen.annotation.OperationLog;
import com.canteen.dto.SetmealDTO;
import com.canteen.dto.SetmealPageQueryDTO;
import com.canteen.mapper.SetmealMapper;
import com.canteen.result.PageResult;
import com.canteen.result.Result;
import com.canteen.service.SetmealService;
import com.canteen.vo.SetmealVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController()
@Api(tags = "套餐管理接口")
@Slf4j
@RequestMapping("/admin/setmeal")
public class SetmealContorller {
    //注入setmealService类
    @Autowired SetmealService setmealService;

    @Autowired
    private SetmealMapper setmealMapper;

    /**
     * 修改套餐
     * @param setmealDTO
     * @return
     */
    @PutMapping()
    @ApiOperation("修改套餐")
    @OperationLog("修改套餐")
    public Result uodateSetmeal(@Valid @RequestBody SetmealDTO setmealDTO) {
        setmealService.update(setmealDTO);
        return Result.success();
    }

    /**
     * 新增套餐
     * @param setmealDTO
     * @return
     */
    @PostMapping()
    @ApiOperation("新增套餐")
    @OperationLog("新增套餐")
    public Result addSetmeal(@Valid @RequestBody SetmealDTO setmealDTO) {
        log.info("新增菜品:{}",setmealDTO);
        setmealService.saveSetmeal(setmealDTO);
        return Result.success();
    }

    /**
     * 套餐起售、停售
     * @param status
     * @param id
     * @return
     */
    @PostMapping("/status/{status}")
    @ApiOperation("套餐起售、停售")
    @OperationLog("套餐起售停售")
    public Result updateStatus(@PathVariable Integer status,Long id) {
        log.info("套餐起售、停售:{}",status,id);
        setmealService.startOrStop(status,id);
        return Result.success();
    }

    /**
     * 套餐分页查询
     * @param setmealPageQueryDTO
     * @return
     */
    @GetMapping("/page")
    @ApiOperation("套餐分页查询")
    public Result<PageResult> page(SetmealPageQueryDTO setmealPageQueryDTO) {
        PageResult pageResult = setmealService.pageQuery(setmealPageQueryDTO);
        return Result.success(pageResult);
    }

    /**
     * 根据id查询套餐
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    @ApiOperation("根据id查询套餐")
    public Result<SetmealVO> getSetmeal(@PathVariable Long id) {
        SetmealVO setmealVO = setmealService.getByIdWithDish(id);
        return Result.success(setmealVO);
    }

    /**
     * 批量删除操作
     * @param ids
     * @return
     */
    @DeleteMapping()
    @ApiOperation("批量删除操作")
    @OperationLog("批量删除套餐")
    public Result delete(@RequestParam List<Long> ids) {
        setmealService.deleteBatch(ids);
        return Result.success();
    }
}
