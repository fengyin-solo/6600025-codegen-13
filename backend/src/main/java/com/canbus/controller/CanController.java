package com.canbus.controller;

import com.canbus.model.CanFrame;
import com.canbus.model.MaintenanceRecord;
import com.canbus.model.MaintenanceReport;
import com.canbus.model.SignalStats;
import com.canbus.service.CanService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class CanController {

    private final CanService canService;
    private int totalFrameCount = 0;

    public CanController(CanService canService) {
        this.canService = canService;
    }

    /**
     * GET /api/frames - return mock CAN frame list
     */
    @GetMapping("/frames")
    public List<CanFrame> getFrames() {
        List<CanFrame> frames = canService.generateMockFrames();
        totalFrameCount += frames.size();
        return frames;
    }

    /**
     * POST /api/dbc/parse - accept DBC text, return parsed messages
     */
    @PostMapping("/dbc/parse")
    public Map<String, Object> parseDbc(@RequestBody String dbcText) {
        return canService.parseDbc(dbcText);
    }

    /**
     * GET /api/stats - return bus statistics
     */
    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        return canService.getStats(totalFrameCount);
    }

    /**
     * POST /api/maintenance/snapshot - create maintenance snapshot
     */
    @PostMapping("/maintenance/snapshot")
    public ResponseEntity<?> createSnapshot(@RequestBody Map<String, Object> request) {
        String name = (String) request.get("name");
        String description = (String) request.get("description");
        String type = (String) request.get("type");

        if (name == null || type == null) {
            Map<String, String> error = new LinkedHashMap<>();
            error.put("error", "name and type are required");
            return ResponseEntity.badRequest().body(error);
        }

        long duration = request.get("duration") != null ? ((Number) request.get("duration")).longValue() : 0;

        @SuppressWarnings("unchecked")
        List<CanFrame> frames = request.get("frames") != null
                ? (List<CanFrame>) request.get("frames")
                : canService.generateMockFrames();

        MaintenanceRecord record = canService.createMaintenanceSnapshot(
                name,
                description != null ? description : "",
                type,
                frames,
                duration
        );

        return ResponseEntity.ok(record);
    }

    /**
     * GET /api/maintenance/records - get all maintenance records
     */
    @GetMapping("/maintenance/records")
    public List<MaintenanceRecord> getMaintenanceRecords(
            @RequestParam(required = false) String type) {
        if (type != null) {
            return canService.getMaintenanceRecordsByType(type);
        }
        return canService.getMaintenanceRecords();
    }

    /**
     * DELETE /api/maintenance/records/{id} - delete a maintenance record
     */
    @DeleteMapping("/maintenance/records/{id}")
    public ResponseEntity<Map<String, String>> deleteMaintenanceRecord(@PathVariable String id) {
        boolean deleted = canService.deleteMaintenanceRecord(id);
        Map<String, String> result = new LinkedHashMap<>();
        if (deleted) {
            result.put("message", "Record deleted successfully");
            return ResponseEntity.ok(result);
        } else {
            result.put("error", "Record not found");
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * POST /api/maintenance/report - generate comparison report
     */
    @PostMapping("/maintenance/report")
    public ResponseEntity<?> generateReport(@RequestBody Map<String, String> request) {
        String beforeId = request.get("beforeId");
        String afterId = request.get("afterId");
        String reportName = request.get("name");

        if (beforeId == null || afterId == null) {
            Map<String, String> error = new LinkedHashMap<>();
            error.put("error", "beforeId and afterId are required");
            return ResponseEntity.badRequest().body(error);
        }

        MaintenanceReport report = canService.generateComparisonReport(
                beforeId,
                afterId,
                reportName != null ? reportName : "保养对比报告"
        );

        if (report == null) {
            Map<String, String> error = new LinkedHashMap<>();
            error.put("error", "Invalid before or after record ID");
            return ResponseEntity.badRequest().body(error);
        }

        return ResponseEntity.ok(report);
    }

    /**
     * GET /api/maintenance/reports - get all maintenance reports
     */
    @GetMapping("/maintenance/reports")
    public List<MaintenanceReport> getMaintenanceReports() {
        return canService.getMaintenanceReports();
    }

    /**
     * DELETE /api/maintenance/reports/{id} - delete a maintenance report
     */
    @DeleteMapping("/maintenance/reports/{id}")
    public ResponseEntity<Map<String, String>> deleteMaintenanceReport(@PathVariable String id) {
        boolean deleted = canService.deleteMaintenanceReport(id);
        Map<String, String> result = new LinkedHashMap<>();
        if (deleted) {
            result.put("message", "Report deleted successfully");
            return ResponseEntity.ok(result);
        } else {
            result.put("error", "Report not found");
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * POST /api/maintenance/stats - calculate signal statistics from frames
     */
    @PostMapping("/maintenance/stats")
    public List<SignalStats> calculateSignalStats(@RequestBody List<CanFrame> frames) {
        return canService.calculateSignalStats(frames);
    }
}
