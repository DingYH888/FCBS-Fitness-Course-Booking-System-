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
 * 预约记录实体，对应表 reservation。
 * 说明：不存在 status 字段，预约状态全部由 activeCourseId 与课程时间动态推导。
 */
@Data
@TableName("reservation")
public class Reservation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 预约学员ID */
    private Long userId;

    /** 被预约课程ID */
    private Long courseId;

    /** 有效预约标记：有效时等于 courseId，取消后置 NULL（需要 ALWAYS 策略才能写入 NULL） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long activeCourseId;

    /** 预约时刻 */
    private LocalDateTime reserveTime;

    /** 取消时刻，未取消为 NULL */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime cancelTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
