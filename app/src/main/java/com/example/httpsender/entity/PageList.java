package com.example.httpsender.entity;


import java.util.ArrayList;
import java.util.List;

/**
 * User: ljx
 * Date: 2018/10/21
 * Time: 13:16
 */
public class PageList<T> {

    private int     curPage; //当前页数
    private int     pageCount; //总页数
    private int     total; //总条数
    private List<T> datas;

    // 读取当前页码。
    public int getCurPage() {
        return curPage;
    }

    // 读取总页数。
    public int getPageCount() {
        return pageCount;
    }

    // 读取记录总数。
    public int getTotal() {
        return total;
    }

    // 读取当前页数据。
    public List<T> getDatas() {
        return datas;
    }

    // 设置当前页码。
    public void setCurPage(int curPage) {
        this.curPage = curPage;
    }

    // 设置总页数。
    public void setPageCount(int pageCount) {
        this.pageCount = pageCount;
    }

    // 设置记录总数。
    public void setTotal(int total) {
        this.total = total;
    }

    // 写入当前页数据。
    public void setDatas(ArrayList<T> datas) {
        this.datas = datas;
    }
}
