package org.familyhealthcare.controller;

import org.familyhealthcare.common.Result;
import org.familyhealthcare.entity.AiAnalysisRecord;
import org.familyhealthcare.entity.HealthAnalysisAutomation;
import org.familyhealthcare.service.HealthAnalysisAutomationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/health-analysis/automations")
public class HealthAnalysisAutomationController {
    @Autowired private HealthAnalysisAutomationService service;
    @GetMapping public Result<List<HealthAnalysisAutomation>> list(){return Result.ok(service.list());}
    @PostMapping public Result<HealthAnalysisAutomation> save(@RequestBody HealthAnalysisAutomation row){return Result.ok(service.save(row));}
    @DeleteMapping("/{id}") public Result<String> delete(@PathVariable Long id){service.delete(id);return Result.okMessage("Deleted");}
    @PostMapping("/{id}/run") public Result<AiAnalysisRecord> run(@PathVariable Long id,@RequestParam(defaultValue="false") boolean acknowledgeUncertain,
            @RequestParam(required=false) Long uncertainRunId,@RequestParam(required=false) String uncertainRunState){
        return Result.ok(service.runNow(id,acknowledgeUncertain,uncertainRunId,uncertainRunState));
    }
    @ExceptionHandler(org.familyhealthcare.service.HealthAnalysisRunConflictException.class)
    @ResponseStatus(org.springframework.http.HttpStatus.CONFLICT)
    public Result<String> staleRun(org.familyhealthcare.service.HealthAnalysisRunConflictException failure){return Result.error(409,failure.getMessage());}
    @GetMapping("/analysis/{id}/review")
    @io.swagger.annotations.ApiOperation("Preview a pending analysis draft")
    public Result<AiAnalysisRecord> preview(@PathVariable Long id) {
        return Result.ok(service.reviewPreview(id));
    }

    @PostMapping("/analysis/{id}/review") public Result<AiAnalysisRecord> review(@PathVariable Long id,@RequestBody Map<String,Object> body){
        if (!(body.get("approved") instanceof Boolean) || !(body.getOrDefault("notify", false) instanceof Boolean)) {
            return Result.error(400, org.familyhealthcare.util.ExportLocalization.text("Invalid review decision.", "请明确选择审核结果。"));
        }
        boolean approved = (Boolean) body.get("approved");
        boolean notify = (Boolean) body.getOrDefault("notify", false);
        return Result.ok(service.reviewAnalysis(id,approved,notify));
    }
}
