package com.canbus.model;

import java.util.List;
import java.util.Map;

public class MaintenanceReport {
    private String id;
    private String name;
    private long createdAt;
    private MaintenanceRecord beforeRecord;
    private MaintenanceRecord afterRecord;
    private List<Map<String, Object>> signalComparisons;
    private List<String> resolvedAnomalies;
    private List<String> improvedSignals;
    private List<String> worsenedSignals;
    private List<String> stableSignals;
    private List<Map<String, String>> attentionNeeded;
    private String overallAssessment;
    private List<String> recommendations;

    public MaintenanceReport() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public MaintenanceRecord getBeforeRecord() { return beforeRecord; }
    public void setBeforeRecord(MaintenanceRecord beforeRecord) { this.beforeRecord = beforeRecord; }

    public MaintenanceRecord getAfterRecord() { return afterRecord; }
    public void setAfterRecord(MaintenanceRecord afterRecord) { this.afterRecord = afterRecord; }

    public List<Map<String, Object>> getSignalComparisons() { return signalComparisons; }
    public void setSignalComparisons(List<Map<String, Object>> signalComparisons) { this.signalComparisons = signalComparisons; }

    public List<String> getResolvedAnomalies() { return resolvedAnomalies; }
    public void setResolvedAnomalies(List<String> resolvedAnomalies) { this.resolvedAnomalies = resolvedAnomalies; }

    public List<String> getImprovedSignals() { return improvedSignals; }
    public void setImprovedSignals(List<String> improvedSignals) { this.improvedSignals = improvedSignals; }

    public List<String> getWorsenedSignals() { return worsenedSignals; }
    public void setWorsenedSignals(List<String> worsenedSignals) { this.worsenedSignals = worsenedSignals; }

    public List<String> getStableSignals() { return stableSignals; }
    public void setStableSignals(List<String> stableSignals) { this.stableSignals = stableSignals; }

    public List<Map<String, String>> getAttentionNeeded() { return attentionNeeded; }
    public void setAttentionNeeded(List<Map<String, String>> attentionNeeded) { this.attentionNeeded = attentionNeeded; }

    public String getOverallAssessment() { return overallAssessment; }
    public void setOverallAssessment(String overallAssessment) { this.overallAssessment = overallAssessment; }

    public List<String> getRecommendations() { return recommendations; }
    public void setRecommendations(List<String> recommendations) { this.recommendations = recommendations; }
}
