package com.example.httpsender.entity;

/**
 * User: ljx
 * Date: 2019-11-18
 * Time: 16:19
 */
public class Name {

    String name;

    // 保存名称信息。
    public Name(String name) {
        this.name = name;
    }

    // 读取名称。
    public String getName() {
        return name;
    }

    // 设置名称。
    public void setName(String name) {
        this.name = name;
    }
}
