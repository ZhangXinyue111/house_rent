package com.javaclimb.houserent.entity;


import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 浏览记录
 */
@Data
@TableName("t_view_record")
public class ViewRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long houseId;
    private Integer num;

}
