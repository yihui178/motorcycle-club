package com.example.common.result;
import lombok.Data;

@Data
public class HttpResult<T> {
    private int code;
    private T data;
    private String message;
    public static <T> HttpResult<T> ok() {
        HttpResult<T> result = new HttpResult<>();
        result.setCode(0);
        result.setMessage("操作成功");
        return result;
    }
    public static <T> HttpResult<T> ok(T data) {
        HttpResult<T> result = new HttpResult<>();
        result.setCode(0);
        result.setData(data);
        result.setMessage("操作成功");
        return result;
    }
    public static <T> HttpResult<T> ok(T data, String message) {
        HttpResult<T> result = new HttpResult<>();
        result.setCode(0);
        result.setData(data);
        result.setMessage(message);
        return result;
    }
    public static <T> HttpResult<T> error(int code, String message) {
        HttpResult<T> result = new HttpResult<>();
        result.setCode(code);
        result.setMessage(message);
        return result;
    }
}