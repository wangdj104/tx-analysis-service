package org.familyhealthcare.service;

import static org.familyhealthcare.util.ExportLocalization.text;

/** 草稿已被其他窗口处理，调用方应刷新原始分析。 */
public final class AiReviewConflictException extends IllegalStateException {
    public AiReviewConflictException() {
        super(text("The analysis has changed. Reload the review queue.", "分析状态已改变，请刷新审核队列。"));
    }
}
