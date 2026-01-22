package com.example.common.exception;

import com.example.common.result.HttpResult;
import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.stream.Collectors;

// common-lib/src/main/java/com/example/common/exception/GlobalExceptionHandler.java

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(SpringException.class)
  public HttpResult<Void> handleSpringException(SpringException e) {
    log.error("业务异常: {}", e.getMessage());
    return HttpResult.error(e.getCode(), e.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public HttpResult<Void> handleValidationException(MethodArgumentNotValidException e) {
    log.warn("参数校验失败: {}", e.getMessage());
    BindingResult bindingResult = e.getBindingResult();
    String errorMessage = bindingResult.getFieldErrors()
            .stream()
            .map(FieldError::getDefaultMessage)
            .collect(Collectors.joining("；"));
    return HttpResult.error(HttpStatus.BAD_REQUEST.value(), errorMessage);
  }

  // ✅ 添加：数据库异常
  @ExceptionHandler(DataAccessException.class)
  public HttpResult<Void> handleDataAccessException(DataAccessException e) {
    log.error("❌ 数据库操作失败", e);
    return HttpResult.error(500, "数据操作失败，请稍后重试");
  }

//  // ✅ 添加：Feign 调用异常
//  @ExceptionHandler(FeignException.class)
//  public HttpResult<Void> handleFeignException(FeignException e) {
//    log.error("❌ 服务调用失败: status={}", e.status(), e);
//    return HttpResult.error(503, "服务暂时不可用，请稍后重试");
//  }

  // ✅ 添加：JWT 异常
  @ExceptionHandler({JwtException.class, io.jsonwebtoken.JwtException.class})
  public HttpResult<Void> handleJwtException(Exception e) {
    log.warn("⚠️ Token 验证失败: {}", e.getMessage());
    return HttpResult.error(401, "登录已过期，请重新登录");
  }

  // ✅ 添加：文件上传异常
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public HttpResult<Void> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e) {
    log.warn("⚠️ 文件大小超限: {}", e.getMessage());
    return HttpResult.error(400, "文件大小超过限制");
  }
  // 不处理 SSE 超时异常
  @ExceptionHandler(AsyncRequestTimeoutException.class)
  public void handleAsyncRequestTimeout(AsyncRequestTimeoutException ex) {
    // SSE 超时是正常行为，不做任何处理
    // 前端会自动重连
  }

  // ✅ 添加：通用异常兜底
  @ExceptionHandler(Exception.class)
  public HttpResult<Void> handleException(Exception e) {
    log.error("❌ 系统异常", e);
    return HttpResult.error(500, "系统繁忙，请稍后重试");
  }
}