package com.javaclimb.houserent.common.dto;

import lombok.Data;

/**
 * 前后端传输的Json格式的数据
 */
@Data
public class JsonResult {
    //返回状态码 0表示失败  1表示成功
    private Integer code;
    //返回的信息
    private String msg;
    //返回的数据
    private Object result;
    //返回数据的构造方法
    public JsonResult(Integer code, String msg, Object result) {
        this.code = code;
        this.msg = msg;
        this.result = result;
    }
    //不返回数据的构造方法
    public JsonResult(Integer code, String msg) {
        this.code = code;
        this.msg = msg;
    }
    //只返回状态码和数据
    public JsonResult(Integer code, Object result) {
        this.code = code;
        this.result = result;
    }
    //成功的返回1
    public static JsonResult success(){
        return new JsonResult(1,"操作成功");
    }
    //成功的返回2
    public static JsonResult success(String msg){
        return new JsonResult(1,msg);
    }
    //成功的返回3
    public static JsonResult success(String msg,Object result){
        return new JsonResult(1,msg,result);
    }

    //错误的返回1
    public static JsonResult error(String msg){
        return new JsonResult(0,msg);
    }
    //错误的返回2
    public static JsonResult error(String msg,Object result){
        return new JsonResult(0,msg,result);
    }
}
