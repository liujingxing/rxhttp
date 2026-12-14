package com.example.httpsender.entity;

/**
 * 文章实体类
 * User: ljx
 * Date: 2019-09-24
 * Time: 10:23
 */
public class Article {


    /**
     * apkLink :
     * audit : 1
     * author :
     * chapterId : 76
     * chapterName : 项目架构
     * collect : false
     * courseId : 13
     * desc :
     * envelopePic :
     * fresh : true
     * id : 9300
     * link : https://mp.weixin.qq.com/s/_6p6vfce7m5E8AwGDg2cZg
     * niceDate : 10小时前
     * niceShareDate : 11小时前
     * origin :
     * prefix :
     * projectLink :
     * publishTime : 1569255115000
     * shareDate : 1569249942000
     * shareUser : ZYLAB
     * superChapterId : 74
     * superChapterName : 热门专题
     * tags : []
     * title : Android 开发中的架构模式 -- MVC / MVP / MVVM
     * type : 0
     * userId : 10577
     * visible : 1
     * zan : 0
     */

    private String apkLink;
    private int     audit;
    private String  author;
    private int     chapterId;
    private String  chapterName;
    private boolean collect;
    private int     courseId;
    private String  desc;
    private String  envelopePic;
    private boolean fresh;
    private int     id;
    private String  link;
    private String  niceDate;
    private String  niceShareDate;
    private String  origin;
    private String  prefix;
    private String  projectLink;
    private long    publishTime;
    private long    shareDate;
    private String  shareUser;
    private int     superChapterId;
    private String  superChapterName;
    private String  title;
    private int     type;
    private int     userId;
    private int     visible;
    private int     zan;

    // 读取文章的安装包链接。
    public String getApkLink() {
        return apkLink;
    }

    // 读取文章的审核状态。
    public int getAudit() {
        return audit;
    }

    // 读取文章的作者。
    public String getAuthor() {
        return author;
    }

    // 读取文章的章节编号。
    public int getChapterId() {
        return chapterId;
    }

    // 读取文章的章节名称。
    public String getChapterName() {
        return chapterName;
    }

    // 读取文章的收藏状态。
    public boolean isCollect() {
        return collect;
    }

    // 读取文章的课程编号。
    public int getCourseId() {
        return courseId;
    }

    // 读取文章的摘要。
    public String getDesc() {
        return desc;
    }

    // 读取文章的封面地址。
    public String getEnvelopePic() {
        return envelopePic;
    }

    // 读取文章的最新标记。
    public boolean isFresh() {
        return fresh;
    }

    // 读取文章的文章编号。
    public int getId() {
        return id;
    }

    // 读取文章的原文地址。
    public String getLink() {
        return link;
    }

    // 读取文章的格式化发布日期。
    public String getNiceDate() {
        return niceDate;
    }

    // 读取文章的格式化分享日期。
    public String getNiceShareDate() {
        return niceShareDate;
    }

    // 读取文章的来源。
    public String getOrigin() {
        return origin;
    }

    // 读取文章的前缀。
    public String getPrefix() {
        return prefix;
    }

    // 读取文章的项目链接。
    public String getProjectLink() {
        return projectLink;
    }

    // 读取文章的发布时间。
    public long getPublishTime() {
        return publishTime;
    }

    // 读取文章的分享时间。
    public long getShareDate() {
        return shareDate;
    }

    // 读取文章的分享者。
    public String getShareUser() {
        return shareUser;
    }

    // 读取文章的父章节编号。
    public int getSuperChapterId() {
        return superChapterId;
    }

    // 读取文章的父章节名称。
    public String getSuperChapterName() {
        return superChapterName;
    }

    // 读取文章的标题。
    public String getTitle() {
        return title;
    }

    // 读取文章的类型。
    public int getType() {
        return type;
    }

    // 读取文章的用户编号。
    public int getUserId() {
        return userId;
    }

    // 读取文章的显示状态。
    public int getVisible() {
        return visible;
    }

    // 读取文章的点赞数。
    public int getZan() {
        return zan;
    }


    // 设置文章的安装包链接。
    public void setApkLink(String apkLink) {
        this.apkLink = apkLink;
    }

    // 设置文章的审核状态。
    public void setAudit(int audit) {
        this.audit = audit;
    }

    // 设置文章的作者。
    public void setAuthor(String author) {
        this.author = author;
    }

    // 设置文章的章节编号。
    public void setChapterId(int chapterId) {
        this.chapterId = chapterId;
    }

    // 设置文章的章节名称。
    public void setChapterName(String chapterName) {
        this.chapterName = chapterName;
    }

    // 设置文章的收藏状态。
    public void setCollect(boolean collect) {
        this.collect = collect;
    }

    // 设置文章的课程编号。
    public void setCourseId(int courseId) {
        this.courseId = courseId;
    }

    // 设置文章的摘要。
    public void setDesc(String desc) {
        this.desc = desc;
    }

    // 设置文章的封面地址。
    public void setEnvelopePic(String envelopePic) {
        this.envelopePic = envelopePic;
    }

    // 设置文章的最新标记。
    public void setFresh(boolean fresh) {
        this.fresh = fresh;
    }

    // 设置文章的文章编号。
    public void setId(int id) {
        this.id = id;
    }

    // 设置文章的原文地址。
    public void setLink(String link) {
        this.link = link;
    }

    // 设置文章的格式化发布日期。
    public void setNiceDate(String niceDate) {
        this.niceDate = niceDate;
    }

    // 设置文章的格式化分享日期。
    public void setNiceShareDate(String niceShareDate) {
        this.niceShareDate = niceShareDate;
    }

    // 设置文章的来源。
    public void setOrigin(String origin) {
        this.origin = origin;
    }

    // 设置文章的前缀。
    public void setPrefix(String prefix) {
        this.prefix = prefix;
    }

    // 设置文章的项目链接。
    public void setProjectLink(String projectLink) {
        this.projectLink = projectLink;
    }

    // 设置文章的发布时间。
    public void setPublishTime(long publishTime) {
        this.publishTime = publishTime;
    }

    // 设置文章的分享时间。
    public void setShareDate(long shareDate) {
        this.shareDate = shareDate;
    }

    // 设置文章的分享者。
    public void setShareUser(String shareUser) {
        this.shareUser = shareUser;
    }

    // 设置文章的父章节编号。
    public void setSuperChapterId(int superChapterId) {
        this.superChapterId = superChapterId;
    }

    // 设置文章的父章节名称。
    public void setSuperChapterName(String superChapterName) {
        this.superChapterName = superChapterName;
    }

    // 更新标题文本。
    public void setTitle(String title) {
        this.title = title;
    }

    // 设置文章的类型。
    public void setType(int type) {
        this.type = type;
    }

    // 设置文章的用户编号。
    public void setUserId(int userId) {
        this.userId = userId;
    }

    // 设置文章的显示状态。
    public void setVisible(int visible) {
        this.visible = visible;
    }

    // 设置文章的点赞数。
    public void setZan(int zan) {
        this.zan = zan;
    }


    // 比较两个实例的业务标识。
    @Override
    public boolean equals(Object o) {
        // 同一实例无需比较字段。
        if (this == o) return true;
        // 排除空对象和不同类型。
        if (o == null || getClass() != o.getClass()) return false;

        Article article = (Article) o;

        return id == article.id;
    }

    // 根据参与相等比较的字段计算散列值。
    @Override
    public int hashCode() {
        return id;
    }
}
