package com.subba.videoagent.model;

/**
 * One published video in the analytics store (work/analytics.json).
 * Stats (views/likes/comments) are entered by hand for now — YouTube /
 * Instagram APIs can fill them automatically later. abWinner records which
 * A/B variant the owner picked for this video, when known.
 */
public class VideoAnalytics {

    private String id;
    private String jobId;       // pipeline job that produced it (optional)
    private String url;
    private String platform;    // youtube / instagram
    private String title;
    private long views;
    private long likes;
    private long comments;
    private String abWinner;

    public VideoAnalytics() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getPlatform() { return platform; }
    public void setPlatform(String platform) { this.platform = platform; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public long getViews() { return views; }
    public void setViews(long views) { this.views = views; }

    public long getLikes() { return likes; }
    public void setLikes(long likes) { this.likes = likes; }

    public long getComments() { return comments; }
    public void setComments(long comments) { this.comments = comments; }

    public String getAbWinner() { return abWinner; }
    public void setAbWinner(String abWinner) { this.abWinner = abWinner; }
}
