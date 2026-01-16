package com.example.common.exception;
import lombok.Getter;
import lombok.Setter;
@Setter
@Getter
public class SpringException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private String msg;
    private int code = 500;
    public SpringException(String msg) {
        super(msg);
        this.msg = msg;
    }
    public SpringException(String msg, int code) {
        super(msg);
        this.msg = msg;
        this.code = code;
    }
    public SpringException(String msg, int code, Throwable e) {
        super(msg, e);
        this.msg = msg;
        this.code = code;
    }
}