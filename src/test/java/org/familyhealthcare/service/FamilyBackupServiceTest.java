package org.familyhealthcare.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.familyhealthcare.service.workflow.WorkflowException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FamilyBackupServiceTest {
    private final FamilyBackupService service = new FamilyBackupService();

    @Test void archiveRoundTripPreservesFreeTextAndOmitsOldConsultationEvents() throws Exception {
        JSONObject root = JSON.parseObject("{\"format\":\"family-health-backup\",\"version\":1,\"tables\":{"
                + "\"patient\":[{\"id\":1,\"name\":\"A\",\"remark\":\"[复查] 下周带报告\"}],"
                + "\"health_event\":[{\"id\":5,\"patient_id\":1,\"event_type\":\"CONSULTATION\"},"
                + "{\"id\":6,\"patient_id\":1,\"source_type\":\"CONSULTATION\"},"
                + "{\"id\":7,\"patient_id\":1,\"source_type\":\"MANUAL\"}],"
                + "\"care_item\":[{\"id\":8,\"patient_id\":1}]}}");
        JSONObject care = root.getJSONObject("tables").getJSONArray("care_item").getJSONObject(0);
        care.put("data_json", "{\"note\":\"{普通备注\"}");
        byte[] zip = FamilyBackupService.zipArchive(root);
        JSONObject tables = service.readArchive(zip).getJSONObject("tables");
        assertEquals("[复查] 下周带报告", tables.getJSONArray("patient").getJSONObject(0).getString("remark"));
        assertEquals(1, tables.getJSONArray("health_event").size());
        assertEquals(7, tables.getJSONArray("health_event").getJSONObject(0).getIntValue("id"));
        Map<?,?> counts = (Map<?,?>) service.preview(zip).get("counts");
        assertEquals(1, counts.get("health_event"));

        // 真正的结构化工作流关联仍须拦截。
        care.put("data_json", "{\"nested\":{\"executionId\":42}}");
        byte[] linked = FamilyBackupService.zipArchive(root);
        assertThrows(IllegalArgumentException.class, () -> service.readArchive(linked));
    }

    @Test void exportOmitsStructuredLinksButKeepsBracketedFreeText() {
        assertTrue(FamilyBackupService.excludedCareData("{\"details\":{\"referenceVersion\":1}}"));
        assertFalse(FamilyBackupService.excludedCareData("{\"note\":\"[复查] 下周带报告\"}"));
    }

    @Test void sameLimitsApplyWhenWritingAndReading() {
        for (boolean compressed : new boolean[]{true,false}) {
            int limit = compressed ? FamilyBackupService.MAX_ZIP_BYTES : FamilyBackupService.MAX_JSON_BYTES;
            assertDoesNotThrow(() -> FamilyBackupService.requireArchiveSize(limit, compressed));
            WorkflowException error = assertThrows(WorkflowException.class,
                    () -> FamilyBackupService.requireArchiveSize(limit + 1L, compressed));
            assertEquals(413, error.getStatus());
        }
    }

    @Test void repeatedRestoreKeepsSuffixAndOnlyReservesLiveNames() {
        SingleConnectionDataSource db = new SingleConnectionDataSource("jdbc:h2:mem:;MODE=MySQL", true);
        try {
            JdbcTemplate jdbc = new JdbcTemplate(db);
            ReflectionTestUtils.setField(service, "jdbc", jdbc);
            jdbc.execute("CREATE TABLE patient(user_id BIGINT, name VARCHAR(100), deleted INT)");
            StringBuilder original = new StringBuilder();
            for(int i=0;i<50;i++)original.appendCodePoint(0x20000);
            String first = service.availableCopyName(1L,original.toString());
            assertEquals(50, first.codePointCount(0, first.length()));
            jdbc.update("INSERT INTO patient VALUES(?,?,0)",1L,first);
            String second = service.availableCopyName(1L,original.toString());
            assertNotEquals(first,second);
            assertEquals(50,second.codePointCount(0,second.length()));
            assertEquals(first,service.availableCopyName(2L,original.toString()));
            jdbc.update("UPDATE patient SET deleted=1 WHERE user_id=?",1L);
            assertEquals(first,service.availableCopyName(1L,original.toString()));
        } finally {
            db.destroy();
        }
    }
}
