package com.canteen.handler;

import com.canteen.constant.MessageConstant;
import com.canteen.exception.BaseException;
import com.canteen.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 全局异常处理器，处理项目中抛出的业务异常
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    private static final Pattern DUPLICATE_ENTRY_PATTERN =
            Pattern.compile("Duplicate entry '([^']*)' for key '([^']*)'");

    /**
     * 捕获业务异常
     * @param ex
     * @return
     */
    @ExceptionHandler
    public Result exceptionHandler(BaseException ex){
        log.error("异常信息：{}", ex.getMessage());
        return Result.error(ex.getMessage());
    }

    /**
     * 处理sql异常
     * @param ex
     * @return
     */
    @ExceptionHandler
    public Result exceptionHandler(SQLIntegrityConstraintViolationException ex){
        String message = ex.getMessage();
        if (message.contains("Duplicate entry")){
            String[] split = message.split(" ");
            String username = split[2];
            String mes = username + "账号已存在";
            return Result.error(mes);
        }else {
            return Result.error(MessageConstant.UNKNOWN_ERROR);
        }

    }

    /**
     * Spring 唯一键冲突异常，解析重复键值给出友好提示
     */
    @ExceptionHandler
    public Result exceptionHandler(DuplicateKeyException ex){
        log.warn("唯一约束冲突：{}", ex.getMessage());
        return Result.error(parseDuplicateKeyMessage(ex.getMessage()));
    }

    private String parseDuplicateKeyMessage(String message){
        if (message == null) {
            return "数据已存在，请勿重复提交";
        }
        Matcher matcher = DUPLICATE_ENTRY_PATTERN.matcher(message);
        if (!matcher.find()) {
            return "数据已存在，请勿重复提交";
        }
        String value = matcher.group(1);
        String key = matcher.group(2);
        if (key.contains("username")) {
            return value + "账号已存在";
        }
        if (key.contains("name")) {
            return value + "名称已存在";
        }
        return "数据已存在，请勿重复提交";
    }

    /**
     * 请求体不是合法JSON或为空
     */
    @ExceptionHandler
    public Result exceptionHandler(HttpMessageNotReadableException ex){
        log.warn("请求体解析失败：{}", ex.getMessage());
        return Result.error("请求体格式错误，请检查JSON内容");
    }

    /**
     * 缺少必填的查询参数
     */
    @ExceptionHandler
    public Result exceptionHandler(MissingServletRequestParameterException ex){
        log.warn("缺少请求参数：{}", ex.getParameterName());
        return Result.error("缺少必要参数：" + ex.getParameterName());
    }

    /**
     * 参数类型不匹配，例如路径变量传了非数字
     */
    @ExceptionHandler
    public Result exceptionHandler(MethodArgumentTypeMismatchException ex){
        log.warn("参数类型错误：{}={}", ex.getName(), ex.getValue());
        return Result.error("参数类型错误：" + ex.getName());
    }

    /**
     * @Valid 校验不通过，取第一条提示返回
     */
    @ExceptionHandler
    public Result exceptionHandler(MethodArgumentNotValidException ex){
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("参数校验失败");
        log.warn("参数校验失败：{}", message);
        return Result.error(message);
    }

    /**
     * 上传文件超过spring限制时给出明确提示
     */
    @ExceptionHandler
    public Result exceptionHandler(MaxUploadSizeExceededException ex){
        log.warn("上传文件超过大小限制：{}", ex.getMessage());
        return Result.error("上传文件不能超过5MB");
    }

    /**
     * 兜底异常，记录完整堆栈，不把内部信息返回给前端
     */
    @ExceptionHandler
    public Result exceptionHandler(Exception ex){
        log.error("系统异常", ex);
        return Result.error("系统繁忙，请稍后重试");
    }
}
