package com.example.httpsender.entity;



/**
 * User: ljx
 * Date: 2019-06-08
 * Time: 10:09
 */
public class DownloadTask {

    private String url;
    private String localPath;

    private float progress;
    private long currentSize;
    private long totalSize;

    private long speed;
    private long remainingTime;

    private int state; //0=未开始 1=等待中 2=下载中 3=暂停中 4=已完成  5=下载失败 6=已取消


    // 以下载地址初始化任务。
    public DownloadTask(String url) {
        this.url = url;
    }

    // 读取任务状态。
    public int getState() {
        return state;
    }

    // 更新任务状态。
    public void setState(int state) {
        this.state = state;
    }

    // 读取请求地址。
    public String getUrl() {
        return url;
    }

    // 设置请求地址。
    public void setUrl(String url) {
        this.url = url;
    }

    // 读取下载保存路径。
    public String getLocalPath() {
        return localPath;
    }

    // 更新下载保存路径。
    public void setLocalPath(String localPath) {
        this.localPath = localPath;
    }

    // 返回传输速度。
    public long getSpeed() {
        return speed;
    }

    // 更新传输速度。
    public void setSpeed(long speed) {
        this.speed = speed;
    }

    // 返回预计剩余时间。
    public long getRemainingTime() {
        return remainingTime;
    }

    // 记录剩余时间。
    public void setRemainingTime(long remainingTime) {
        this.remainingTime = remainingTime;
    }

    // 获取下载进度。
    public float getProgress() {
        return progress;
    }

    // 更新完成百分比。
    public void setProgress(float progress) {
        this.progress = progress;
    }

    // 读取已传输字节数。
    public long getCurrentSize() {
        return currentSize;
    }

    // 记录已传输字节数。
    public void setCurrentSize(long currentSize) {
        this.currentSize = currentSize;
    }

    // 读取总字节数。
    public long getTotalSize() {
        return totalSize;
    }

    // 更新总字节数。
    public void setTotalSize(long totalSize) {
        this.totalSize = totalSize;
    }

    // 比较两个实例的业务标识。
    @Override
    public boolean equals(Object o) {
        // 同一实例无需比较字段。
        if (this == o) return true;
        // 排除空对象和不同类型。
        if (o == null || getClass() != o.getClass()) return false;

        DownloadTask task = (DownloadTask) o;

        return url.equals(task.url);
    }

    // 根据参与相等比较的字段计算散列值。
    @Override
    public int hashCode() {
        return url.hashCode();
    }
}
