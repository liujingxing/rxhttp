package com.example.httpsender.entity;

/**
 * User: ljx
 * Date: 2019-11-18
 * Time: 14:51
 */
public class Location {

    private double longitude;
    private double latitude;

    // 记录位置坐标。
    public Location(double longitude, double latitude) {
        this.longitude = longitude;
        this.latitude = latitude;
    }

    // 读取经度。
    public double getLongitude() {
        return longitude;
    }

    // 读取纬度。
    public double getLatitude() {
        return latitude;
    }
}
