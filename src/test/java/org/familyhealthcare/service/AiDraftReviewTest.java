package org.familyhealthcare.service;

import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.familyhealthcare.entity.AiAnalysisRecord;
import org.familyhealthcare.mapper.AiAnalysisRecordMapper;
import org.familyhealthcare.util.DataScopeHelper;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiDraftReviewTest {
    @Test void staleDoctorAndOwnerDecisionsCannotOverwriteEachOther() {
        JdbcDataSource db = new JdbcDataSource();
        db.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(db);
        jdbc.execute("create table ai_analysis_record(id bigint primary key, patient_id bigint, user_id bigint, " +
                "review_status varchar(30), reviewed_by bigint, reviewed_at timestamp)");
        jdbc.update("insert into ai_analysis_record values(1, 2, 3, 'REVIEW_REQUIRED', null, null)");
        Configuration config = new Configuration(new Environment("review", new JdbcTransactionFactory(), db));
        config.addMapper(AiAnalysisRecordMapper.class);
        try (SqlSession session = new SqlSessionFactoryBuilder().build(config).openSession(true)) {
            AiAnalysisRecordMapper mapper = session.getMapper(AiAnalysisRecordMapper.class);
            LocalDateTime now = LocalDateTime.now();
            assertEquals(0, mapper.reviewPending(1L, 2L, 4L, 4L, "APPROVED", now));
            assertEquals(0, mapper.reviewPending(1L, 8L, null, 5L, "APPROVED", now));
            assertEquals(1, mapper.reviewPending(1L, 2L, 3L, 3L, "APPROVED", now));
            assertEquals(0, mapper.reviewPending(1L, 2L, null, 5L, "REJECTED", now));
            assertEquals("APPROVED", jdbc.queryForObject("select review_status from ai_analysis_record", String.class));
            assertEquals(3L, jdbc.queryForObject("select reviewed_by from ai_analysis_record", Long.class).longValue());
        }
    }

    @Test void onlySuccessfulTransitionMayNotifyAndMissingChannelsAreReported() {
        AiAnalysisRecordMapper mapper = mock(AiAnalysisRecordMapper.class);
        DataScopeHelper scope = mock(DataScopeHelper.class);
        NotificationDeliveryService delivery = mock(NotificationDeliveryService.class);
        HealthAnalysisAutomationService service = new HealthAnalysisAutomationService();
        ReflectionTestUtils.setField(service, "analysisRecords", mapper);
        ReflectionTestUtils.setField(service, "scope", scope);
        ReflectionTestUtils.setField(service, "delivery", delivery);
        when(scope.requireUserId()).thenReturn(3L);
        when(mapper.selectById(1L)).thenAnswer(call -> {
            AiAnalysisRecord record = new AiAnalysisRecord();
            record.setUserId(3L);
            record.setPatientId(2L);
            record.setId(1L);
            record.setReviewStatus("REVIEW_REQUIRED");
            record.setAnalysisContent("draft");
            return record;
        });
        when(mapper.reviewPending(eq(1L), eq(2L), eq(3L), eq(3L), eq("APPROVED"), any())).thenReturn(1, 0);
        when(delivery.notifyUserOutcomes(eq(3L), anyCollection(), anyString(), anyString(), anyString()))
                .thenReturn(Collections.emptyMap());
        assertEquals(Boolean.FALSE, service.reviewAnalysis(1L,true,true).getReviewNotificationDelivered());
        assertThrows(AiReviewConflictException.class, () -> service.reviewAnalysis(1L,true,true));
        verify(delivery, times(1)).notifyUserOutcomes(eq(3L), anyCollection(), eq("HEALTH_ANALYSIS_REVIEWED"), anyString(), eq("draft"));
        assertThrows(IllegalArgumentException.class, () -> service.reviewPreview(999L));
    }
}
