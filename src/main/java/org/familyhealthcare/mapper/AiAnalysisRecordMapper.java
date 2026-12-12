package org.familyhealthcare.mapper;

import org.familyhealthcare.entity.AiAnalysisRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import java.time.LocalDateTime;

/**
 * AI 分析记录
 */
@Mapper
public interface AiAnalysisRecordMapper extends BaseMapper<AiAnalysisRecord> {
    /** 医生分配权限由服务校验，个人草稿还要限定保存账号。两个入口共同抢占同一次待审核状态。 */
    @Update({"<script>",
            "UPDATE ai_analysis_record SET review_status=#{decision}, reviewed_by=#{reviewer}, reviewed_at=#{reviewedAt}",
            "WHERE id=#{id} AND patient_id=#{patientId} AND review_status='REVIEW_REQUIRED'",
            "<if test='owner != null'>AND user_id=#{owner}</if>",
            "</script>"})
    int reviewPending(@Param("id") Long id, @Param("patientId") Long patientId,
                      @Param("owner") Long owner, @Param("reviewer") Long reviewer,
                      @Param("decision") String decision, @Param("reviewedAt") LocalDateTime reviewedAt);

}
