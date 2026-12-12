package org.familyhealthcare.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.familyhealthcare.entity.BpPatternAnalysis;
import org.familyhealthcare.entity.DialysisRecord;
import org.familyhealthcare.entity.DryWeightMonthly;
import org.familyhealthcare.mapper.BpPatternAnalysisMapper;
import org.familyhealthcare.mapper.DialysisRecordMapper;
import org.familyhealthcare.service.AiAnalysisException;
import org.familyhealthcare.service.ComplicationRecordService;
import org.familyhealthcare.service.DialysisRecordService;
import org.familyhealthcare.service.DialysisScheduleService;
import org.familyhealthcare.service.DryWeightMonthlyService;
import org.familyhealthcare.service.MedicationService;
import org.familyhealthcare.service.PatientClinicalService;
import org.familyhealthcare.util.DataScopeHelper;
import org.familyhealthcare.vo.DialysisStatsVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.i18n.LocaleContext;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DialysisAnalysisTest {
    private final DataScopeHelper scope = mock(DataScopeHelper.class);
    private final DialysisRecordMapper records = mock(DialysisRecordMapper.class);
    private final DryWeightMonthlyService weights = mock(DryWeightMonthlyService.class);
    private final DialysisRecordServiceImpl dialysis = new DialysisRecordServiceImpl();

    DialysisAnalysisTest() {
        when(scope.requireUserId()).thenReturn(9L);
        ReflectionTestUtils.setField(dialysis, "baseMapper", records);
        ReflectionTestUtils.setField(dialysis, "dataScopeHelper", scope);
        ReflectionTestUtils.setField(dialysis, "dryWeightMonthlyService", weights);
        ReflectionTestUtils.setField(dialysis, "scheduleService", mock(DialysisScheduleService.class));
    }

    private DialysisRecord session(int day, Integer systolic, String gain) {
        DialysisRecord row = new DialysisRecord();
        row.setPatientId(7L);
        row.setRecordDate(LocalDate.of(2026, 5, day));
        row.setSystolicBp(systolic);
        row.setWeightGain(gain == null ? null : new BigDecimal(gain));
        row.setRecordType("NORMAL");
        return row;
    }

    private final RestTemplate provider = mock(RestTemplate.class);

    private AiAnalysisServiceImpl analysisService(String key, String url) {
        AiAnalysisServiceImpl service = new AiAnalysisServiceImpl();
        DialysisRecordService source = mock(DialysisRecordService.class);
        when(source.getStatistics("month", "2026-05", 7L)).thenReturn(new DialysisStatsVO());
        when(source.getChartData("month", "2026-05", 7L)).thenReturn(new DialysisStatsVO());
        ReflectionTestUtils.setField(service, "dialysisRecordService", source);
        ReflectionTestUtils.setField(service, "dataScopeHelper", scope);
        ReflectionTestUtils.setField(service, "dryWeightMonthlyService", weights);
        ReflectionTestUtils.setField(service, "patientClinicalService", mock(PatientClinicalService.class));
        ReflectionTestUtils.setField(service, "complicationRecordService", mock(ComplicationRecordService.class));
        ReflectionTestUtils.setField(service, "medicationService", mock(MedicationService.class));
        ReflectionTestUtils.setField(service, "restTemplate", provider);
        ReflectionTestUtils.setField(service, "apiKey", key);
        ReflectionTestUtils.setField(service, "apiUrl", url);
        return service;
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \t", "　"})
    void missingConfigurationStopsManualAndScheduledAnalysisBeforeAnyRequest(String missing) {
        LocaleContext previous = LocaleContextHolder.getLocaleContext();
        try {
            AiAnalysisServiceImpl manual = analysisService(missing, "https://provider.invalid/v1");
            LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
            AiAnalysisException failure = assertThrows(AiAnalysisException.class,
                    () -> manual.analyzeDialysisData("month", "2026-05", 7L));
            assertEquals(AiAnalysisException.Reason.CONFIGURATION_MISSING, failure.getReason());
            assertFalse(failure.isOutcomeUncertain());
            assertEquals("AI 分析服务配置尚未就绪，请联系管理员。", failure.getMessage());

            AiAnalysisServiceImpl scheduled = analysisService("mock", missing);
            LocaleContextHolder.setLocale(Locale.ENGLISH);
            AiAnalysisException taskFailure = assertThrows(AiAnalysisException.class,
                    () -> scheduled.analyzeHealthSnapshot(7L, 7, Collections.singletonList("DIALYSIS")));
            assertEquals(AiAnalysisException.Reason.CONFIGURATION_MISSING, taskFailure.getReason());
            assertFalse(taskFailure.isOutcomeUncertain());
            assertEquals("AI analysis is not configured. Contact your administrator.", taskFailure.getMessage());
            verifyNoInteractions(provider);
        } finally {
            LocaleContextHolder.setLocaleContext(previous);
        }
    }

    @Test
    void configuredAnalysisPreservesProviderResultsAndFailureSemantics() {
        AiAnalysisServiceImpl service = analysisService("mock", "https://provider.invalid/v1/responses");
        when(provider.postForObject(eq("https://provider.invalid/v1/chat/completions"), any(HttpEntity.class), eq(String.class)))
                .thenReturn("{\"choices\":[{\"message\":{\"content\":\"synthetic result\"}}]}")
                .thenReturn("{\"choices\":[]}")
                .thenReturn("{\"choices\":[{\"message\":{\"content\":\" \"}}]}")
                .thenThrow(new ResourceAccessException("synthetic timeout"));

        assertEquals("synthetic result", service.analyzeHealthSnapshot(7L, 7, Collections.singletonList("DIALYSIS")));
        AiAnalysisException invalid = assertThrows(AiAnalysisException.class,
                () -> service.analyzeDialysisData("month", "2026-05", 7L));
        assertEquals(AiAnalysisException.Reason.INVALID_RESPONSE, invalid.getReason());
        assertFalse(invalid.isOutcomeUncertain());
        AiAnalysisException empty = assertThrows(AiAnalysisException.class,
                () -> service.analyzeHealthSnapshot(7L, 7, Collections.singletonList("DIALYSIS")));
        assertEquals(AiAnalysisException.Reason.EMPTY_RESULT, empty.getReason());
        AiAnalysisException timeout = assertThrows(AiAnalysisException.class,
                () -> service.analyzeHealthSnapshot(7L, 7, Collections.singletonList("DIALYSIS")));
        assertEquals(AiAnalysisException.Reason.TRANSPORT_FAILURE, timeout.getReason());
        assertTrue(timeout.isOutcomeUncertain());
        assertFalse(timeout.getMessage().contains("synthetic timeout"));
        verify(provider, times(4)).postForObject(anyString(), any(HttpEntity.class), eq(String.class));
    }

    @Test
    void correlationUsesOnlyPairedSessionsAndNeverInfersPostureAcrossDates() {
        BpPatternAnalysisServiceImpl service = new BpPatternAnalysisServiceImpl();
        DialysisRecordService source = mock(DialysisRecordService.class);
        BpPatternAnalysisMapper analyses = mock(BpPatternAnalysisMapper.class);
        ReflectionTestUtils.setField(service, "dialysisRecordService", source);
        ReflectionTestUtils.setField(service, "dataScopeHelper", scope);
        ReflectionTestUtils.setField(service, "baseMapper", analyses);
        when(source.listByFilter("month", "2026-05", 7L))
                .thenReturn(Arrays.asList(session(3, 135, "3"), session(2, 110, null), session(1, null, "1")))
                .thenReturn(Arrays.asList(session(3, 135, "3"), session(2, 110, "1"), session(1, null, "9")))
                .thenReturn(Arrays.asList(session(3, 135, "3"), session(2, 110, "3")))
                .thenReturn(Collections.singletonList(session(1, null, "1")));
        BpPatternAnalysis result = service.analyze(7L, "month", "2026-05");
        assertNull(result.getOrthostaticCount());
        assertNull(result.getCorrelationWeightGainBp());
        assertEquals(new BigDecimal("122.5"), result.getAvgSystolic());
        assertEquals(new BigDecimal("1.000"), service.analyze(7L, "month", "2026-05").getCorrelationWeightGainBp());
        assertNull(service.analyze(7L, "month", "2026-05").getCorrelationWeightGainBp());
        assertThrows(IllegalArgumentException.class, () -> service.analyze(7L, "month", "2026-05"));
        verify(analyses, times(3)).insert(any());
    }

    @Test
    void emptyMeasurementsAreNotZeroAndActualZeroIsPreserved() {
        DialysisRecord row = session(1, null, null);
        row.setRecordType("INCOMPLETE");
        when(records.selectList(any())).thenReturn(Collections.singletonList(row));
        DialysisStatsVO stats = dialysis.getStatistics("month", "2026-05", 7L);
        assertNull(stats.getAvgSystolicBp());
        assertNull(stats.getBpAbnormalCount());
        assertNull(stats.getAvgWeightGain());
        assertNull(stats.getDehydrationMatchRate());
        row.setRecordType("NORMAL");
        row.setWeightGain(BigDecimal.ZERO);
        row.setDehydrationStatus("TOO_MUCH");
        stats = dialysis.getStatistics("month", "2026-05", 7L);
        assertEquals(new BigDecimal("0.00"), stats.getAvgWeightGain());
        assertEquals(new BigDecimal("0.0"), stats.getDehydrationMatchRate());
    }

    @Test
    void oneLookupPerReadUsesCurrentMonthAndRetiresDeletedThresholds() {
        DialysisRecord first = session(1, 120, "3");
        first.setWeight5pct(new BigDecimal("1.00"));
        DialysisRecord second = session(3, 120, "4");
        DryWeightMonthly reference = new DryWeightMonthly();
        reference.setPatientId(7L);
        reference.setYearMonth("2026-05");
        reference.setDryWeight(new BigDecimal("60.00"));
        when(records.selectList(any())).thenReturn(Arrays.asList(first, second));
        when(weights.list(any())).thenReturn(Collections.singletonList(reference)).thenReturn(Collections.emptyList());
        DialysisStatsVO chart = dialysis.getChartData("month", "2026-05", 7L);
        assertEquals(new BigDecimal("1.80"), chart.getWeight3pctList().get(0));
        assertEquals(new BigDecimal("3.00"), chart.getWeight5pctList().get(1));
        verify(weights).list(any());
        dialysis.listByFilter("month", "2026-05", 7L);
        assertNull(first.getDryWeight());
        assertNull(first.getWeight5pct());
        assertNull(second.getWeight3pct());
        verify(weights, times(2)).list(any());
        verify(weights, never()).getDryWeightByMonth(any(), any());
    }

    @Test
    void explicitNullClearsInputsAndInfersIntervalWhileOmittedInputsRemain() throws Exception {
        DialysisRecord stored = session(5, 128, "2");
        stored.setId(42L);
        stored.setDiastolicBp(76);
        stored.setSessionMinutes(240);
        stored.setIntervalDays(2);
        stored.setLastOffWeight(new BigDecimal("60"));
        stored.setOnWeight(new BigDecimal("62"));
        stored.setOffWeight(new BigDecimal("60"));
        when(records.selectOne(any())).thenReturn(stored).thenReturn(session(1, null, null));
        when(records.updateEffectiveRecord(stored)).thenReturn(1);
        DialysisRecord patch = new ObjectMapper().readValue(
                "{\"id\":42,\"systolicBp\":null,\"intervalDays\":null,\"sessionMinutes\":null,\"urr\":0}", DialysisRecord.class);
        assertTrue(dialysis.updateRecord(patch));
        assertNull(stored.getSystolicBp());
        assertNull(stored.getSessionMinutes());
        assertEquals(76, stored.getDiastolicBp());
        assertEquals(BigDecimal.ZERO, stored.getUrr());
        assertEquals(4, stored.getIntervalDays());
        assertEquals(new BigDecimal("0.50"), stored.getDailyWeightGain());
    }
}
