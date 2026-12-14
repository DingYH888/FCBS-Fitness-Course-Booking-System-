package com.yuhao.fitness.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 教练实体，对应表 coach。
 */
@Data
@TableName("coach")
public class Coach {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 教练姓名 */
    private String name;

    /** 性别：1 男 / 2 女 */
    private Integer gender;

    /** 职称或专长 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String title;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String phone;

    /** 简介 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String intro;

    /** 头像相对路径 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String avatar;

    /** 1 在职 / 0 离职 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
