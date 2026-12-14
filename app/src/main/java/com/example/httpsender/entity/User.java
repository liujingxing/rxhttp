package com.example.httpsender.entity;

/**
 * User: ljx
 * Date: 2019-12-04
 * Time: 12:13
 */
public class User {

    private static User mUser;

    private String token;

    // 获取共享用户。
    public static User get() {
        // 首次访问时延迟创建用户实例。
        if (mUser == null) {
            synchronized (User.class) {
                // 首次访问时延迟创建用户实例。
                if (mUser == null)
                    mUser = new User();
            }
        }
        return mUser;
    }

    // 读取登录凭证。
    public String getToken() {
        return token;
    }

    // 更新登录凭证。
    public void setToken(String token) {
        this.token = token;
    }
}
