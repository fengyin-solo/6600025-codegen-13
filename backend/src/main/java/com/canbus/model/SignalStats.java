package com.canbus.model;

public class SignalStats {
    private String name;
    private String unit;
    private double avgValue;
    private double minValue;
    private double maxValue;
    private double latestValue;
    private int sampleCount;
    private int abnormalCount;
    private double abnormalRate;

    public SignalStats() {}

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public double getAvgValue() { return avgValue; }
    public void setAvgValue(double avgValue) { this.avgValue = avgValue; }

    public double getMinValue() { return minValue; }
    public void setMinValue(double minValue) { this.minValue = minValue; }

    public double getMaxValue() { return maxValue; }
    public void setMaxValue(double maxValue) { this.maxValue = maxValue; }

    public double getLatestValue() { return latestValue; }
    public void setLatestValue(double latestValue) { this.latestValue = latestValue; }

    public int getSampleCount() { return sampleCount; }
    public void setSampleCount(int sampleCount) { this.sampleCount = sampleCount; }

    public int getAbnormalCount() { return abnormalCount; }
    public void setAbnormalCount(int abnormalCount) { this.abnormalCount = abnormalCount; }

    public double getAbnormalRate() { return abnormalRate; }
    public void setAbnormalRate(double abnormalRate) { this.abnormalRate = abnormalRate; }
}
