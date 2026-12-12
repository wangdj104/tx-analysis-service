package org.familyhealthcare.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.familyhealthcare.entity.BpPatternAnalysis;
import org.familyhealthcare.entity.DialysisRecord;
import org.familyhealthcare.entity.DryWeightMonthly;
import org.familyhealthcare.mapper.BpPatternAnalysisMapper;
import org.familyhealthcare.mapper.DialysisRecordMapper;
import org.familyhealthcare.service.DialysisRecordService;
import org.familyhealthcare.service.DialysisScheduleService;
import org.familyhealthcare.service.DryWeightMonthlyService;
import org.familyhealthcare.util.DataScopeHelper;
import org.familyhealthcare.vo.DialysisStatsVO;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;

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
