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
 * 课程实体，对应表 course。
 * 说明：bookedCount 是冗余计数，只能由预约/取消的条件更新维护，编辑课程时不得覆盖。
 */
@Data
@TableName("course")
public class Course {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 课程名称 */
    private String name;

    /** 授课教练ID */
    private Long coachId;

    /** 上课开始时间 */
    private LocalDateTime startTime;

    /** 上课结束时间 */
    private LocalDateTime endTime;

    /** 课程总容量 */
    private Integer capacity;

    /** 已预约人数（冗余计数，由预约/取消事务原子维护） */
    private Integer bookedCount;

    /** 课程介绍 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String intro;

    /** 配图相对路径 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String image;

    /** 1 已上架 / 0 已下架 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
