package org.familyhealthcare.service;

import org.familyhealthcare.util.DataScopeHelper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ClinicalImportIdentityTest {
    @Test void deviceFallbackIsIndependentOfBatchButPreservesDistinctReadings() {
        ClinicalImportService service = new ClinicalImportService();
        ReflectionTestUtils.setField(service,"scope",mock(DataScopeHelper.class));
        ReflectionTestUtils.setField(service,"factsRepository",mock(ClinicalImportFactsRepository.class));
        Map<String,Object> bp = ClinicalImportFacts.map("date","2026-12-11","systolic",126,"diastolic",72);
        Map<String,Object> bg = ClinicalImportFacts.map("date","2026-12-11","glucose",5,"unit","mmol/L");
        List<?> first = rows(service,Arrays.asList(bp,bg));
        assertNotEquals(id(first,0),id(first,1));
        List<?> reordered = rows(service,Arrays.asList(bg,bp));
        assertEquals(id(first,0),id(reordered,1));
        assertEquals(id(first,1),id(rows(service,Collections.singletonList(bg)),0));
        bp.put("systolic",129);
        assertNotEquals(id(first,0),id(rows(service,Collections.singletonList(bp)),0));
        bp.put("sourceExternalId","stable-id");
        assertEquals("stable-id",id(rows(service,Collections.singletonList(bp)),0));
    }

    private List<?> rows(ClinicalImportService service,List<?> readings) {
        return (List<?>)service.preview(1L,ClinicalImportFacts.map("readings",readings)).get("items");
    }
    private Object id(List<?> list,int index) {
        return ((Map<?,?>)list.get(index)).get("externalId");
    }
}
