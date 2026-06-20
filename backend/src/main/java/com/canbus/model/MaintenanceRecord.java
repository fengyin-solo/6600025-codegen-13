package com.canbus.model;

import java.util.List;

public class MaintenanceRecord {
    private String id;
    private String name;
    private String description;
    private long timestamp;
    private String type;
    private List<SignalStats> signalStats;
    private int frameCount;
    private long duration;

    public MaintenanceRecord() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public List<SignalStats> getSignalStats() { return signalStats; }
    public void setSignalStats(List<SignalStats> signalStats) { this.signalStats = signalStats; }

    public int getFrameCount() { return frameCount; }
    public void setFrameCount(int frameCount) { this.frameCount = frameCount; }

    public long getDuration() { return duration; }
    public void setDuration(long duration) { this.duration = duration; }
}
