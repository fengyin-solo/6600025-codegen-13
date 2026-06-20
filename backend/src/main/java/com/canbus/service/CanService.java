package com.canbus.service;

import com.canbus.model.CanFrame;
import com.canbus.model.MaintenanceRecord;
import com.canbus.model.MaintenanceReport;
import com.canbus.model.SignalStats;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class CanService {

    private static final int[] MESSAGE_IDS = {0x7DF, 0x7E8, 0x7E9, 0x7EA, 0x7EB};
    private final Random random = new Random();
    private int frameCounter = 0;

    private final List<MaintenanceRecord> maintenanceRecords = new ArrayList<>();
    private final List<MaintenanceReport> maintenanceReports = new ArrayList<>();

    private static final Map<String, Map<String, Double>> NORMAL_RANGES = new LinkedHashMap<>();

    static {
        Map<String, Double> rpmRange = new LinkedHashMap<>();
        rpmRange.put("min", 600.0);
        rpmRange.put("max", 6000.0);
        rpmRange.put("unit", "rpm");
        NORMAL_RANGES.put("EngineRPM", rpmRange);

        Map<String, Double> speedRange = new LinkedHashMap<>();
        speedRange.put("min", 0.0);
        speedRange.put("max", 180.0);
        speedRange.put("unit", "km/h");
        NORMAL_RANGES.put("VehicleSpeed", speedRange);

        Map<String, Double> tempRange = new LinkedHashMap<>();
        tempRange.put("min", 70.0);
        tempRange.put("max", 105.0);
        tempRange.put("unit", "degC");
        NORMAL_RANGES.put("CoolantTemp", tempRange);

        Map<String, Double> throttleRange = new LinkedHashMap<>();
        throttleRange.put("min", 0.0);
        throttleRange.put("max", 100.0);
        throttleRange.put("unit", "%");
        NORMAL_RANGES.put("ThrottlePosition", throttleRange);

        Map<String, Double> loadRange = new LinkedHashMap<>();
        loadRange.put("min", 0.0);
        loadRange.put("max", 85.0);
        loadRange.put("unit", "%");
        NORMAL_RANGES.put("EngineLoad", loadRange);
    }

    /**
     * Generate 20 mock OBD-II CAN frames with realistic values
     */
    public List<CanFrame> generateMockFrames() {
        List<CanFrame> frames = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            frames.add(generateSingleFrame());
        }
        return frames;
    }

    private CanFrame generateSingleFrame() {
        int arbId = MESSAGE_IDS[random.nextInt(MESSAGE_IDS.length)];

        double rpm = 800 + random.nextDouble() * 5200;
        double speed = random.nextDouble() * 120;
        double temp = 70 + random.nextDouble() * 35;
        double throttle = random.nextDouble() * 100;
        double load = random.nextDouble() * 100;

        int rpmRaw = (int) Math.round(rpm / 0.25);
        int rpmLow = rpmRaw & 0xFF;
        int rpmHigh = (rpmRaw >> 8) & 0xFF;
        int speedByte = ((int) speed) & 0xFF;
        int tempByte = ((int) temp + 40) & 0xFF;
        int throttleByte = ((int) Math.round(throttle / 0.392)) & 0xFF;
        int loadByte = ((int) Math.round(load / 0.392)) & 0xFF;

        String data = String.format("%02X %02X %02X %02X %02X %02X 00 00",
                rpmLow, rpmHigh, speedByte, tempByte, throttleByte, loadByte);

        Map<String, Double> decoded = new LinkedHashMap<>();
        decoded.put("EngineRPM", Math.round(rpm * 100.0) / 100.0);
        decoded.put("VehicleSpeed", Math.round(speed * 100.0) / 100.0);
        decoded.put("CoolantTemp", Math.round(temp * 100.0) / 100.0);
        decoded.put("ThrottlePosition", Math.round(throttle * 100.0) / 100.0);
        decoded.put("EngineLoad", Math.round(load * 100.0) / 100.0);

        String direction = random.nextDouble() > 0.3 ? "RX" : "TX";

        return new CanFrame(
                "frame-" + (++frameCounter),
                System.currentTimeMillis(),
                arbId,
                8,
                data,
                decoded,
                direction
        );
    }

    /**
     * Parse DBC text and return message definitions
     */
    public Map<String, Object> parseDbc(String text) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> messages = new ArrayList<>();

        String[] lines = text.split("\n");
        Map<String, Object> currentMsg = null;
        List<Map<String, Object>> signals = null;

        for (String line : lines) {
            String trimmed = line.trim();

            if (trimmed.matches("^BO_\\s+\\d+.*")) {
                String[] parts = trimmed.split("\\s+");
                if (parts.length >= 4) {
                    currentMsg = new LinkedHashMap<>();
                    currentMsg.put("id", Integer.parseInt(parts[1]));
                    String nameDlc = parts[2];
                    String name = nameDlc.endsWith(":") ? nameDlc.substring(0, nameDlc.length() - 1) : nameDlc;
                    currentMsg.put("name", name);
                    currentMsg.put("dlc", Integer.parseInt(parts[3]));
                    currentMsg.put("sender", parts.length > 4 ? parts[4] : "Unknown");
                    signals = new ArrayList<>();
                    currentMsg.put("signals", signals);
                    messages.add(currentMsg);
                }
            } else if (trimmed.matches("^SG_\\s+.*") && signals != null) {
                Map<String, Object> sig = new LinkedHashMap<>();
                String[] parts = trimmed.split("\\s+");
                if (parts.length >= 2) {
                    sig.put("name", parts[1]);
                    signals.add(sig);
                }
            } else if (trimmed.isEmpty()) {
                currentMsg = null;
                signals = null;
            }
        }

        result.put("messages", messages);
        result.put("messageCount", messages.size());
        return result;
    }

    /**
     * Decode a frame using signal definitions (simplified)
     */
    public Map<String, Double> decodeFrame(CanFrame frame) {
        return frame.getDecoded() != null ? frame.getDecoded() : new LinkedHashMap<>();
    }

    /**
     * Get bus statistics
     */
    public Map<String, Object> getStats(int totalFrames) {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalFrames", totalFrames);
        stats.put("rxCount", (int) (totalFrames * 0.7));
        stats.put("txCount", (int) (totalFrames * 0.3));
        stats.put("errorCount", 0);
        stats.put("busLoad", 15 + random.nextDouble() * 30);
        stats.put("lastUpdate", System.currentTimeMillis());
        return stats;
    }

    /**
     * Calculate signal statistics from frames
     */
    public List<SignalStats> calculateSignalStats(List<CanFrame> frames) {
        Map<String, List<Double>> signalValues = new LinkedHashMap<>();

        for (CanFrame frame : frames) {
            if (frame.getDecoded() != null) {
                for (Map.Entry<String, Double> entry : frame.getDecoded().entrySet()) {
                    String signalName = entry.getKey();
                    Double value = entry.getValue();
                    signalValues.computeIfAbsent(signalName, k -> new ArrayList<>()).add(value);
                }
            }
        }

        List<SignalStats> statsList = new ArrayList<>();
        for (Map.Entry<String, List<Double>> entry : signalValues.entrySet()) {
            String name = entry.getKey();
            List<Double> values = entry.getValue();

            if (values.isEmpty()) continue;

            double avgValue = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            double minValue = values.stream().mapToDouble(Double::doubleValue).min().orElse(0);
            double maxValue = values.stream().mapToDouble(Double::doubleValue).max().orElse(0);
            double latestValue = values.get(values.size() - 1);

            int abnormalCount = 0;
            Map<String, Double> range = NORMAL_RANGES.get(name);
            if (range != null) {
                double min = range.get("min");
                double max = range.get("max");
                for (double v : values) {
                    if (v < min || v > max) abnormalCount++;
                }
            }

            double abnormalRate = values.size() > 0 ? Math.round((abnormalCount * 10000.0) / values.size()) / 100.0 : 0;

            SignalStats stats = new SignalStats();
            stats.setName(name);
            stats.setUnit(range != null ? range.get("unit").toString() : "");
            stats.setAvgValue(Math.round(avgValue * 100.0) / 100.0);
            stats.setMinValue(Math.round(minValue * 100.0) / 100.0);
            stats.setMaxValue(Math.round(maxValue * 100.0) / 100.0);
            stats.setLatestValue(Math.round(latestValue * 100.0) / 100.0);
            stats.setSampleCount(values.size());
            stats.setAbnormalCount(abnormalCount);
            stats.setAbnormalRate(abnormalRate);

            statsList.add(stats);
        }

        return statsList;
    }

    /**
     * Create a maintenance snapshot record
     */
    public MaintenanceRecord createMaintenanceSnapshot(String name, String description, String type, List<CanFrame> frames, long duration) {
        MaintenanceRecord record = new MaintenanceRecord();
        record.setId("maint-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 9));
        record.setName(name);
        record.setDescription(description);
        record.setTimestamp(System.currentTimeMillis());
        record.setType(type);
        record.setSignalStats(calculateSignalStats(frames));
        record.setFrameCount(frames.size());
        record.setDuration(duration);

        maintenanceRecords.add(record);
        return record;
    }

    /**
     * Get all maintenance records
     */
    public List<MaintenanceRecord> getMaintenanceRecords() {
        return maintenanceRecords;
    }

    /**
     * Get maintenance records by type
     */
    public List<MaintenanceRecord> getMaintenanceRecordsByType(String type) {
        return maintenanceRecords.stream()
                .filter(r -> type.equals(r.getType()))
                .collect(Collectors.toList());
    }

    /**
     * Delete a maintenance record
     */
    public boolean deleteMaintenanceRecord(String id) {
        return maintenanceRecords.removeIf(r -> id.equals(r.getId()));
    }

    /**
     * Generate comparison report from before and after records
     */
    public MaintenanceReport generateComparisonReport(String beforeId, String afterId, String reportName) {
        MaintenanceRecord beforeRecord = maintenanceRecords.stream()
                .filter(r -> beforeId.equals(r.getId()))
                .findFirst().orElse(null);
        MaintenanceRecord afterRecord = maintenanceRecords.stream()
                .filter(r -> afterId.equals(r.getId()))
                .findFirst().orElse(null);

        if (beforeRecord == null || afterRecord == null) {
            return null;
        }

        Map<String, SignalStats> beforeStatsMap = new LinkedHashMap<>();
        Map<String, SignalStats> afterStatsMap = new LinkedHashMap<>();

        for (SignalStats s : beforeRecord.getSignalStats()) {
            beforeStatsMap.put(s.getName(), s);
        }
        for (SignalStats s : afterRecord.getSignalStats()) {
            afterStatsMap.put(s.getName(), s);
        }

        List<Map<String, Object>> signalComparisons = new ArrayList<>();
        List<String> resolvedAnomalies = new ArrayList<>();
        List<String> improvedSignals = new ArrayList<>();
        List<String> worsenedSignals = new ArrayList<>();
        List<String> stableSignals = new ArrayList<>();
        List<Map<String, String>> attentionNeeded = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();

        for (Map.Entry<String, SignalStats> entry : afterStatsMap.entrySet()) {
            String name = entry.getKey();
            SignalStats afterStats = entry.getValue();
            SignalStats beforeStats = beforeStatsMap.get(name);

            if (beforeStats == null) continue;

            double beforeAvg = beforeStats.getAvgValue();
            double afterAvg = afterStats.getAvgValue();
            double changePercent = beforeAvg != 0 ? Math.round(((afterAvg - beforeAvg) / Math.abs(beforeAvg)) * 10000) / 100.0 : 0;

            String status = "stable";
            String description = "";

            boolean beforeHadAnomaly = beforeStats.getAbnormalRate() > 0;
            boolean afterHasAnomaly = afterStats.getAbnormalRate() > 0;

            if (beforeHadAnomaly && !afterHasAnomaly) {
                status = "resolved";
                description = name + " 异常已完全消除，异常率从 " + beforeStats.getAbnormalRate() + "% 降至 0%";
                resolvedAnomalies.add(name);
            } else if (beforeHadAnomaly && afterHasAnomaly) {
                if (afterStats.getAbnormalRate() < beforeStats.getAbnormalRate() * 0.7) {
                    status = "improved";
                    description = name + " 异常情况改善，异常率从 " + beforeStats.getAbnormalRate() + "% 降至 " + afterStats.getAbnormalRate() + "%";
                    improvedSignals.add(name);
                } else if (afterStats.getAbnormalRate() > beforeStats.getAbnormalRate() * 1.3) {
                    status = "worsened";
                    description = name + " 异常情况恶化，异常率从 " + beforeStats.getAbnormalRate() + "% 升至 " + afterStats.getAbnormalRate() + "%";
                    worsenedSignals.add(name);
                }
            } else if (!beforeHadAnomaly && afterHasAnomaly) {
                status = "worsened";
                description = name + " 出现新异常，异常率 " + afterStats.getAbnormalRate() + "%";
                worsenedSignals.add(name);
            } else {
                double absChange = Math.abs(changePercent);
                if (absChange > 15) {
                    status = changePercent < 0 ? "improved" : "worsened";
                    description = name + " " + (changePercent > 0 ? "上升" : "下降") + " " + Math.abs(changePercent) + "%";
                    if (changePercent > 0) worsenedSignals.add(name);
                    else improvedSignals.add(name);
                } else {
                    description = name + " 保持稳定，变化 " + changePercent + "%";
                    stableSignals.add(name);
                }
            }

            if (afterHasAnomaly) {
                Map<String, Double> range = NORMAL_RANGES.get(name);
                String severity = "low";
                String issue = "";

                if (range != null) {
                    double min = range.get("min");
                    double max = range.get("max");
                    if (afterStats.getMaxValue() > max * 1.2 || afterStats.getMinValue() < min * 0.8) {
                        severity = "high";
                        issue = name + " 严重超出正常范围 [" + min + "-" + max + " " + range.get("unit") + "]，实测 " + afterStats.getMinValue() + "-" + afterStats.getMaxValue() + " " + afterStats.getUnit();
                    } else if (afterStats.getAbnormalRate() > 20) {
                        severity = "high";
                        issue = name + " 异常率高达 " + afterStats.getAbnormalRate() + "%，需重点关注";
                    } else if (afterStats.getAbnormalRate() > 5) {
                        severity = "medium";
                        issue = name + " 存在偶发异常，异常率 " + afterStats.getAbnormalRate() + "%";
                    } else {
                        severity = "low";
                        issue = name + " 轻微异常，建议持续观察";
                    }
                } else {
                    issue = name + " 异常率 " + afterStats.getAbnormalRate() + "%";
                }

                Map<String, String> attention = new LinkedHashMap<>();
                attention.put("signal", name);
                attention.put("issue", issue);
                attention.put("severity", severity);
                attentionNeeded.add(attention);
            }

            Map<String, Object> comp = new LinkedHashMap<>();
            comp.put("name", name);
            comp.put("unit", afterStats.getUnit());
            comp.put("beforeAvg", beforeAvg);
            comp.put("afterAvg", afterAvg);
            comp.put("changePercent", changePercent);
            comp.put("beforeAbnormalRate", beforeStats.getAbnormalRate());
            comp.put("afterAbnormalRate", afterStats.getAbnormalRate());
            comp.put("status", status);
            comp.put("description", description);
            signalComparisons.add(comp);
        }

        if (!worsenedSignals.isEmpty()) {
            recommendations.add("建议对以下信号进行进一步检查：" + String.join("、", worsenedSignals));
        }
        boolean hasHighSeverity = attentionNeeded.stream().anyMatch(a -> "high".equals(a.get("severity")));
        if (hasHighSeverity) {
            recommendations.add("存在高优先级异常信号，建议立即进行专业诊断");
        }
        if (!resolvedAnomalies.isEmpty()) {
            recommendations.add("保养效果良好，以下异常已解决：" + String.join("、", resolvedAnomalies));
        }
        if (!improvedSignals.isEmpty()) {
            recommendations.add("以下信号有所改善，继续保持观察：" + String.join("、", improvedSignals));
        }
        if (stableSignals.size() == signalComparisons.size()) {
            recommendations.add("所有信号运行稳定，车辆状态良好");
        }

        String overallAssessment;
        int totalSignals = signalComparisons.size();
        double resolvedRate = totalSignals > 0 ? (double) resolvedAnomalies.size() / totalSignals : 0;
        double improvedRate = totalSignals > 0 ? (double) improvedSignals.size() / totalSignals : 0;
        double worsenedRate = totalSignals > 0 ? (double) worsenedSignals.size() / totalSignals : 0;
        long highSeverityCount = attentionNeeded.stream().filter(a -> "high".equals(a.get("severity"))).count();

        if (highSeverityCount > 0) {
            overallAssessment = "保养后仍存在严重异常，建议立即进行专业检修";
        } else if (worsenedRate > 0.3) {
            overallAssessment = "保养效果未达预期，多项指标出现恶化，需要进一步检查";
        } else if (resolvedRate + improvedRate > 0.5) {
            overallAssessment = "保养效果显著，多项异常已解决或改善，车辆状态良好";
        } else if (worsenedRate == 0) {
            overallAssessment = "保养效果稳定，所有信号正常运行";
        } else {
            overallAssessment = "保养有一定效果，但仍有部分信号需要关注";
        }

        MaintenanceReport report = new MaintenanceReport();
        report.setId("report-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 9));
        report.setName(reportName);
        report.setCreatedAt(System.currentTimeMillis());
        report.setBeforeRecord(beforeRecord);
        report.setAfterRecord(afterRecord);
        report.setSignalComparisons(signalComparisons);
        report.setResolvedAnomalies(resolvedAnomalies);
        report.setImprovedSignals(improvedSignals);
        report.setWorsenedSignals(worsenedSignals);
        report.setStableSignals(stableSignals);
        report.setAttentionNeeded(attentionNeeded);
        report.setOverallAssessment(overallAssessment);
        report.setRecommendations(recommendations);

        maintenanceReports.add(report);
        return report;
    }

    /**
     * Get all maintenance reports
     */
    public List<MaintenanceReport> getMaintenanceReports() {
        return maintenanceReports;
    }

    /**
     * Delete a maintenance report
     */
    public boolean deleteMaintenanceReport(String id) {
        return maintenanceReports.removeIf(r -> id.equals(r.getId()));
    }
}
