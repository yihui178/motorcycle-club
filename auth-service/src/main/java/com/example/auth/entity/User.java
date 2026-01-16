package com.example.auth.entity;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import com.alibaba.excel.converters.longconverter.LongStringConverter;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * <p>
 * 
 * </p>
 *
 * @author yh
 * @since 2025-09-29
 */

@Data
@TableName("user")
public class User implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID（导出时转为文本，避免精度丢失）
     */
    @ExcelProperty(value = "用户ID", converter = LongStringConverter.class)
    @ColumnWidth(20) // 设置列宽
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 姓名
     */
    @ExcelProperty("姓名")
    @TableField("name")
    private String name;

    /**
     * 密码
     */
    @ExcelProperty("密码")
    @TableField("password")
    private String password;

    /**
     * 年龄
     */
    @ExcelProperty("年龄")
    @TableField("age")
    private Integer age;

    /**
     * 邮箱
     */
    @ExcelProperty("邮箱")
    @TableField("email")
    private String email;

    /**
     * 角色
     */
    @ExcelProperty("角色")
    @TableField("role")
    private String role;


}
