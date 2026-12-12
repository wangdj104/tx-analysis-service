package org.familyhealthcare.service.impl;

import org.familyhealthcare.entity.Medication;
import org.familyhealthcare.entity.MedicationReminder;
import org.familyhealthcare.mapper.MedicationMapper;
import org.familyhealthcare.mapper.MedicationReminderMapper;
import org.familyhealthcare.mapper.MedicationIntakeMapper;
import org.familyhealthcare.entity.MedicationIntake;
import org.familyhealthcare.service.MedicationReminderService;
import org.familyhealthcare.service.NotificationDeliveryService;
import org.familyhealthcare.service.NotificationDeliveryService.GateDecision;
import org.familyhealthcare.service.careplan.CarePlanNotificationTransport.DeliveryOutcome;
import org.familyhealthcare.service.medicationexecution.MedicationTrackingGuard;
import org.familyhealthcare.util.CurrentUserUtil;
import org.familyhealthcare.util.DataScopeHelper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Medication RemindersplanServiceimplement
 */
@Service
public class MedicationReminderServiceImpl extends ServiceImpl<MedicationReminderMapper, MedicationReminder> implements MedicationReminderService {

    private static final int MISSED_AFTER_MINUTES = 60;
    @Autowired private MedicationTrackingGuard tracking;
    @Autowired private org.familyhealthcare.service.medicationexecution.MedicationTrackedReminderAdapter tracked;

    private static final Logger log = LoggerFactory.getLogger(MedicationReminderServiceImpl.class);

    @Autowired
    private org.familyhealthcare.service.UserLanguagePreferenceService languagePreference;

    @Autowired
    private DataScopeHelper dataScopeHelper;

    @Autowired
    private MedicationMapper medicationMapper;

    @Autowired
    private MedicationIntakeMapper medicationIntakeMapper;

    @Override
    public List<MedicationReminder> listByPatient(Long patientId) {
        if (patientId == null) {
            return java.util.Collections.emptyList();
        }
        Long userId = dataScopeHelper.requireUserId();
        QueryWrapper<MedicationReminder> qw = new QueryWrapper<>();
        if (!CurrentUserUtil.isAdmin()) {
            dataScopeHelper.applyUserScope(qw);
        }
        qw.eq("patient_id", patientId).orderByAsc("remind_time");
        List<MedicationReminder> list = baseMapper.selectList(qw);
        // populateMedicationinformation
        boolean modern=tracking.storageAvailable();
        for (MedicationReminder reminder : list) {
            if(modern)tracking.decorateReminder(reminder);
            if (reminder.getMedicationId() != null) {
                Medication med = medicationMapper.selectById(reminder.getMedicationId());
                reminder.setMedication(med);
            }
        }
        return list;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean saveOrUpdateReminder(MedicationReminder record) {
        Long userId = dataScopeHelper.requireUserId();
        if (record.getPatientId() == null) {
            throw new IllegalStateException("Select a patient");
        }
        dataScopeHelper.requirePatient(record.getPatientId());
        tracking.requireLegacyReminderWriteAllowed(userId,record.getPatientId(),record.getMedicationId(),record.getId());
        Medication medication = medicationMapper.selectById(record.getMedicationId());
        if (medication == null || !record.getPatientId().equals(medication.getPatientId()))
            throw new IllegalArgumentException("SelectcurrentFamily Member Medication");
        try { record.setRemindTime(LocalTime.parse(record.getRemindTime()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))); }
        catch (RuntimeException e) { throw new IllegalArgumentException("ReminderTimeformatshouldfor  HH:mm"); }
        if (record.getRepeatDays() != null && !record.getRepeatDays().trim().isEmpty()
                && java.util.Arrays.stream(record.getRepeatDays().split(",")).anyMatch(day -> !day.trim().matches("[1-7]")))
            throw new IllegalArgumentException("duplicateWeekshouldfor weekoneto weekDay");
        record.setUserId(userId);
        if (record.getEnabled() == null) {
            record.setEnabled(1);
        }
        if (record.getId() != null) {
            MedicationReminder existing = getById(record.getId());
            if (existing == null) return false;
            dataScopeHelper.requirePatientOrOwner(existing.getPatientId(), existing.getUserId());
            if (!record.getPatientId().equals(existing.getPatientId())) throw new IllegalArgumentException("cannotwill Remindermoveto OtherFamily Member");
            record.setUserId(existing.getUserId());
            record.setLastTriggerAt(existing.getLastTriggerAt());
            boolean changed=updateById(record);if(changed)tracking.reminderInputsChanged(userId,record.getPatientId(),record.getMedicationId());return changed;
        } else {
            boolean changed=save(record);if(changed)tracking.reminderInputsChanged(userId,record.getPatientId(),record.getMedicationId());return changed;
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean toggleEnabled(Long id) {
        MedicationReminder existing = getById(id);
        if (existing == null) {
            return false;
        }
        tracking.requireLegacyReminderWriteAllowed(dataScopeHelper.requireUserId(),existing.getPatientId(),existing.getMedicationId(),id);
        existing=getById(id);dataScopeHelper.requirePatientOrOwner(existing.getPatientId(), existing.getUserId());
        existing.setEnabled(existing.getEnabled() != null && existing.getEnabled() == 1 ? 0 : 1);
        boolean changed=updateById(existing);if(changed)tracking.reminderInputsChanged(dataScopeHelper.requireUserId(),existing.getPatientId(),existing.getMedicationId());return changed;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean deleteOwned(Long id) {
        MedicationReminder existing = getById(id);
        if (existing == null) {
            return false;
        }
        dataScopeHelper.requirePatientOrOwner(existing.getPatientId(), existing.getUserId());
        tracking.requireLegacyReminderWriteAllowed(dataScopeHelper.requireUserId(),existing.getPatientId(),existing.getMedicationId(),id);
        boolean changed=removeById(id);if(changed)tracking.reminderInputsChanged(dataScopeHelper.requireUserId(),existing.getPatientId(),existing.getMedicationId());return changed;
    }

    @Autowired private NotificationDeliveryService delivery;

    private boolean matches(MedicationReminder reminder, java.time.LocalDate date) {
        if (!Integer.valueOf(1).equals(reminder.getEnabled())) return false;
        if (reminder.getCreatedAt() != null && date.isBefore(reminder.getCreatedAt().toLocalDate())) return false;
        Medication med = reminder.getMedicationId() == null ? null : medicationMapper.selectById(reminder.getMedicationId());
        if (med == null || !Integer.valueOf(1).equals(med.getIsActive())
                || !Objects.equals(med.getPatientId(), reminder.getPatientId())) return false;
        String days = reminder.getRepeatDays();
        return days == null || days.trim().isEmpty() || java.util.Arrays.stream(days.split(","))
                .anyMatch(day -> day.trim().equals(String.valueOf(date.getDayOfWeek().getValue())));
    }

    @Override
    public synchronized void ensureDailyTasks(Long patientId, java.time.LocalDate date) {
        if(patientId!=null)tracked.ensureDailyTasks(patientId,date);
        boolean modern=tracking.storageAvailable();
        QueryWrapper<MedicationReminder> query = new QueryWrapper<>();
        if(modern)query.eq("workflow_version",0).isNull("execution_id");
        if (patientId != null) query.eq("patient_id", patientId);
        List<MedicationReminder> reminders = baseMapper.selectList(query);
        java.util.Map<Long, MedicationReminder> valid = new java.util.HashMap<>();
        for (MedicationReminder reminder : reminders) {
            if (!matches(reminder, date)) continue;
            LocalDateTime scheduled;
            try { scheduled = date.atTime(LocalTime.parse(reminder.getRemindTime())); }
            catch (RuntimeException e) { log.warn("Invalid reminder time, planID={}", reminder.getId()); continue; }
            valid.put(reminder.getId(), reminder);
            QueryWrapper<MedicationIntake> q = new QueryWrapper<MedicationIntake>()
                    .eq("reminder_id", reminder.getId()).eq("scheduled_at", scheduled);
            MedicationIntake existing = medicationIntakeMapper.selectOne(q);
            if (existing == null) {
                if (!tracking.canGenerateLegacyIntake(reminder)) continue;
                MedicationIntake intake = new MedicationIntake();
                intake.setUserId(reminder.getUserId()); intake.setPatientId(reminder.getPatientId());
                intake.setReminderId(reminder.getId()); intake.setMedicationId(reminder.getMedicationId());
                intake.setScheduledAt(scheduled); intake.setStatus("PENDING"); intake.setDosage(reminder.getDosage());
                try { medicationIntakeMapper.insert(intake); }
                catch (org.springframework.dao.DuplicateKeyException ignored) { /* Another request generated it. */ }
            } else if (!"TAKEN".equals(existing.getStatus()) && !"SKIPPED".equals(existing.getStatus())) {
                if (!"CANCELLED".equals(existing.getStatus()) && Objects.equals(existing.getMedicationId(), reminder.getMedicationId())
                        && Objects.equals(existing.getDosage(), reminder.getDosage())) continue;
                String previousStatus = existing.getStatus();
                existing.setMedicationId(reminder.getMedicationId()); existing.setDosage(reminder.getDosage());
                if ("CANCELLED".equals(existing.getStatus())) { existing.setStatus("PENDING"); existing.setReason(""); }
                updateLegacyIntake(existing, previousStatus, new UpdateWrapper<MedicationIntake>()
                        .set("medication_id", existing.getMedicationId()).set("dosage", existing.getDosage())
                        .set("status", existing.getStatus()).set("reason", existing.getReason()));
            }
        }
        QueryWrapper<MedicationIntake> q = new QueryWrapper<MedicationIntake>()
                .ge("scheduled_at", date.atStartOfDay()).lt("scheduled_at", date.plusDays(1).atStartOfDay())
                .in("status", "PENDING", "SNOOZED", "MISSED");
        if(modern)q.eq("workflow_version",0).isNull("execution_id");
        if (patientId != null) q.eq("patient_id", patientId);
        for (MedicationIntake intake : medicationIntakeMapper.selectList(q)) {
            String previousStatus = intake.getStatus();
            MedicationReminder reminder = valid.get(intake.getReminderId());
            boolean unchanged = reminder != null && java.util.Objects.equals(intake.getPatientId(), reminder.getPatientId())
                    && java.util.Objects.equals(intake.getMedicationId(), reminder.getMedicationId())
                    && intake.getScheduledAt().toLocalTime().equals(LocalTime.parse(reminder.getRemindTime()));
            if (unchanged && Objects.equals(intake.getDosage(), reminder.getDosage())) continue;
            if (!unchanged) { intake.setStatus("CANCELLED"); intake.setReason("The reminder or medication was disabled, deleted, or changed"); }
            else intake.setDosage(reminder.getDosage());
            updateLegacyIntake(intake, previousStatus, new UpdateWrapper<MedicationIntake>()
                    .set("status", intake.getStatus()).set("reason", intake.getReason()).set("dosage", intake.getDosage()));
        }
    }

    @Override
    public synchronized void checkAndTriggerReminders() {
        Instant instant = Instant.now();
        tracked.materializeDue(instant);
        tracked.processDueIntakes(instant);
        // 普通提醒与每日任务、稍后提醒共用应用时区，协作用药仍按各自的排程时区处理。
        LocalDateTime now = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
        ensureDailyTasks(null, now.toLocalDate());
        QueryWrapper<MedicationIntake> dueQuery = new QueryWrapper<MedicationIntake>()
                .in("status", "PENDING", "SNOOZED")
                .le("scheduled_at", now)
                .and(q -> q.isNull("snooze_until").or().le("snooze_until", now))
                .orderByDesc("scheduled_at", "id");
        if (tracking.storageAvailable()) dueQuery.eq("workflow_version", 0).isNull("execution_id");
        for (MedicationIntake intake : medicationIntakeMapper.selectList(dueQuery)) {
            try {
                processDueReminder(intake, now);
            } catch (RuntimeException failure) {
                log.warn("处理普通用药提醒失败，服药记录 ID={}", intake.getId(), failure);
            }
        }
    }

    private void processDueReminder(MedicationIntake intake, LocalDateTime now) {
        String previous = intake.getStatus();
        MedicationReminder plan = intake.getReminderId() == null ? null : baseMapper.selectById(intake.getReminderId());
        if (plan == null || !matches(plan, intake.getScheduledAt().toLocalDate())
                || !Objects.equals(plan.getMedicationId(), intake.getMedicationId())
                || !Objects.equals(plan.getPatientId(), intake.getPatientId())
                || !Objects.equals(plan.getUserId(), intake.getUserId())
                || !intake.getScheduledAt().toLocalTime().equals(LocalTime.parse(plan.getRemindTime()))) {
            intake.setStatus("CANCELLED");
            updateTaskStatus(intake, previous);
            return;
        }

        LocalDateTime due = intake.getSnoozeUntil() == null ? intake.getScheduledAt() : intake.getSnoozeUntil();
        if (due.isAfter(now)) return;
        // 沿用原来的漏服时限。过期任务仅更新状态，不补发历史剂量或覆盖今天的发送记录。
        if (due.isBefore(now.minusMinutes(MISSED_AFTER_MINUTES))) {
            intake.setStatus("MISSED");
            updateTaskStatus(intake, previous);
            return;
        }
        // 升级前已成功发送的普通提醒没有回执，保留原标记。用户主动延后会产生新的发送时刻。
        boolean snoozed = "SNOOZED".equals(previous);
        if (!snoozed && plan.getLastTriggerAt() != null && !plan.getLastTriggerAt().isBefore(intake.getScheduledAt())) return;
        Medication medication = medicationMapper.selectById(intake.getMedicationId());
        if (medication == null) return;
        String content = medication.getDrugName() + " · " + intake.getScheduledAt() + " · " + reminderDose(intake);
        ReminderGate gate = new ReminderGate(intake, plan);
        NotificationDeliveryService.GuardedBatchResult batch = delivery.notifyUserOutcomesGuarded(
                intake.getUserId(), Collections.emptyList(), MedicationTrackingGuard.REMINDER_EVENT,
                MedicationTrackingGuard.REMINDER_TITLE, content, gate, (channel, outcome) -> {});
        // 没有可用渠道时尚未尝试外发，允许在本次有效期内重新检查。
        if (gate.receipt == null) return;
        Collection<DeliveryOutcome> outcomes = batch.getAttemptedOutcomes().values();
        DeliveryOutcome result = outcomes.isEmpty() || outcomes.contains(DeliveryOutcome.UNKNOWN)
                ? DeliveryOutcome.UNKNOWN : outcomes.contains(DeliveryOutcome.DELIVERED)
                ? DeliveryOutcome.DELIVERED : DeliveryOutcome.FAILED;
        tracking.recordLegacyReminderResult(gate.receipt, result);
        if (result != DeliveryOutcome.DELIVERED) {
            log.warn("普通用药提醒未完全确认，服药记录 ID={}，回执 ID={}，结果={}", intake.getId(), gate.receipt, result);
        }
        if (outcomes.contains(DeliveryOutcome.DELIVERED)) {
            // 仅推进已成功的计划时间。跨日延后的旧任务不能抢占下一次计划的提醒。
            tracking.mutateLegacyIntake(intake, previous, () -> {
                UpdateWrapper<MedicationReminder> marker = new UpdateWrapper<MedicationReminder>()
                        .eq("id", plan.getId()).eq("patient_id", intake.getPatientId())
                        .eq("medication_id", intake.getMedicationId())
                        .and(q -> q.isNull("last_trigger_at").or().lt("last_trigger_at", intake.getScheduledAt()))
                        .set("last_trigger_at", intake.getScheduledAt());
                if (tracking.storageAvailable()) marker.eq("workflow_version", 0).isNull("execution_id");
                baseMapper.update(null, marker);
            });
        }
        if (snoozed) {
            intake.setStatus("PENDING");
            updateTaskStatus(intake, previous);
        }
    }

    /** 首个可用渠道在发送前占用本次提醒，后续渠道仍须逐个核对当前权限。 */
    private final class ReminderGate implements NotificationDeliveryService.BeforeAttemptGate {
        private final MedicationIntake intake;
        private final MedicationReminder plan;
        private Long receipt;

        ReminderGate(MedicationIntake intake, MedicationReminder plan) {
            this.intake = intake;
            this.plan = plan;
        }

        @Override
        public GateDecision beforeRecipient(Long userId) {
            return Objects.equals(intake.getUserId(), userId) ? GateDecision.ALLOW : GateDecision.STOP;
        }

        @Override
        public GateDecision beforeChannel(Long userId, Long channelId) {
            if (!Objects.equals(intake.getUserId(), userId)) return GateDecision.STOP;
            try {
                if (receipt == null) {
                    receipt = tracking.claimLegacyReminder(intake, plan);
                    return receipt == null ? GateDecision.STOP : GateDecision.ALLOW;
                }
                return tracking.admitLegacyIntakeNotification(intake, intake.getStatus()) ? GateDecision.ALLOW : GateDecision.STOP;
            } catch (RuntimeException failure) {
                log.warn("核对提醒发送资格失败，服药记录 ID={}，渠道 ID={}", intake.getId(), channelId, failure);
                return GateDecision.STOP;
            }
        }
    }

    private void updateTaskStatus(MedicationIntake intake, String previousStatus) {
        updateLegacyIntake(intake,previousStatus,new UpdateWrapper<MedicationIntake>().set("status",intake.getStatus()));
    }
    private void updateLegacyIntake(MedicationIntake intake,String previousStatus,UpdateWrapper<MedicationIntake> update) {
        update.eq("id",intake.getId()).eq("patient_id",intake.getPatientId()).eq("medication_id",intake.getMedicationId()).eq("user_id",intake.getUserId()).eq("status",previousStatus);
        if(tracking.storageAvailable())update.eq("workflow_version",0).isNull("execution_id").isNull("reconciliation_id");
        tracking.mutateLegacyIntake(intake,previousStatus,()->medicationIntakeMapper.update(null,update));
    }
    /** A stored dosage is clinical source text, even when it matches the old fallback exactly. */
    private String reminderDose(MedicationIntake intake) {
        if (intake.getDosage() != null) return intake.getDosage();
        String language = languagePreference == null ? "en-US" : languagePreference.get(intake.getUserId());
        return language != null && language.startsWith("zh") ? "遵医嘱" : "As prescribed";
    }

}
