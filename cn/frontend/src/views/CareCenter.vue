<template>
  <section class="care-center" aria-labelledby="care-heading" v-loading="loading && !refreshingToday && tab!=='questions' && tab!=='goals' && tab!=='appointments'">
    <WorkspacePageHeader title-id="care-heading">
      <template #title>{{ mode === 'PATIENT' ? '我的照护' : '家人照护' }}</template>
      <div class="care-context">
        <strong>{{ selectedPatientName || (patientId ? '当前患者档案' : '请在顶部选择患者') }}</strong>
        <span v-if="patientId" class="care-record-id">#{{ patientId }}</span>
        <span v-if="mode==='FAMILY' && selectedMember" class="family-pending">待关注 {{ pendingCount(selectedMember) }} 项</span>
        <details v-if="mode==='FAMILY' && otherMembers.length" ref="memberPicker" class="family-picker" @keydown.esc="closeMemberPicker">
          <summary>切换家人 ({{ otherMembers.length }})</summary>
          <div class="family-choices">
            <button v-for="member in otherMembers" :key="member.patient.id" type="button" @click="selectCarePatient(member.patient.id)">
              <strong>{{ member.patient.name }}</strong>
              <span class="care-record-id">#{{ member.patient.id }}</span>
              <span class="family-pending">待关注 {{ pendingCount(member) }} 项</span>
            </button>
          </div>
        </details>
      </div>
      <template #actions>
<div class="care-controls">
      <el-radio-group v-model="mode" aria-label="照护角色"><el-radio-button value="PATIENT">我是患者</el-radio-button><el-radio-button value="FAMILY">我是照护者</el-radio-button></el-radio-group>
      <div class="care-controls__utilities">
        <el-switch v-model="senior" active-text="大字模式" aria-label="大字模式"/>
        <details ref="careOptions" class="care-options" @keydown.esc="closeCareOptions">
          <summary>照护选项</summary>
          <div class="care-toolbar" @click="closeCareOptions">
            <el-button @click="joinVisible=true">加入共享照护</el-button>
            <el-button @click="selectCareTab('backup')">备份与恢复</el-button>
            <el-button :loading="loading" @click="reload">刷新</el-button>
          </div>
        </details>
      </div>
    </div>
      </template>
    </WorkspacePageHeader>
    <el-alert v-if="!patientId" title="请选择家庭成员，或使用邀请码加入共享照护。" :closable="false" type="info"/>
    <label ref="sectionPicker" class="section-picker">
      <span>切换功能</span>
      <select :value="tab" @change="pickSection">
        <optgroup label="今天与就诊">
          <option value="today" :disabled="!patientId">今日</option>
          <option value="appointments" :disabled="!patientId">预约</option>
          <option value="symptoms" :disabled="!patientId || !legacyAvailable">症状</option>
          <option value="questions" :disabled="!patientId">{{ questionText('title') }}</option>
        </optgroup>
        <optgroup label="用药管理">
          <option value="orders" :disabled="!patientId || !legacyAvailable">用药医嘱</option>
          <option value="stock" :disabled="!patientId">药品库存</option>
        </optgroup>
        <optgroup label="照护协作">
          <option value="goals">共同照护目标</option>
          <option value="assistance">家庭交接与陪诊</option>
          <option value="family" :disabled="!patientId || !legacyAvailable">家庭协作</option>
        </optgroup>
        <optgroup label="档案管理">
          <option value="settings" :disabled="!patientId || !legacyAvailable">照护设置</option>
          <option value="backup">备份与恢复</option>
        </optgroup>
      </select>
    </label>
    <el-tabs ref="careTabs" v-model="tab" class="care-tabs" :before-leave="beforeCareTabLeave">
      <el-tab-pane label="今日" name="today" :disabled="!patientId">
        <template v-if="!typedNarrowMode">
        <div v-if="legacyAvailable" class="daily-care-intro" aria-live="polite">
          <span v-if="refreshingToday" role="status">正在更新今日安排…</span>
          <h2>今日用药与近期安排</h2>
          <p>用药待办 {{ pendingMedicationCount }} 项 · 未来 7 天及逾期待办 {{ dueTasks.length }} 项</p>
        </div>
        <section v-if="legacyAvailable||measurementFlow.state.capabilities?.canAdopt" class="quick-actions" aria-label="记录健康"><el-button class="quick-actions__primary" type="primary" @click="openQuick"><span>记录健康<small>血压 / 血糖</small></span></el-button><el-button v-if="legacyAvailable" @click="open('SYMPTOM')">记录症状</el-button><el-button v-if="legacyAvailable" @click="open('QUESTION')">添加就诊问题</el-button><el-button v-if="legacyAvailable&&mode==='FAMILY'" @click="open('HANDOVER')">添加家庭交接</el-button></section>
        <MeasurementWorkflowStatus v-if="!quickVisible" has-follow-up-list :flow="measurementFlow" source-type="BP_SELF_MONITOR" @saved="quickReplaySaved" /><SourceMeasurementPanel v-if="measurementFlow.state.source||measurementFlow.state.receipt||measurementFlow.state.sourceReadPhase!=='idle'" :flow="measurementFlow" @changed="reload" />
        <p v-if="legacyError" data-testid="legacy-care-restricted" role="status">{{legacyError}}</p>
        <template v-if="legacyAvailable">

        <div class="care-columns" :aria-busy="refreshingToday" :inert="refreshingToday"><section class="care-card"><div class="care-card__heading"><h2>今日用药</h2><span class="care-count">{{pendingMedicationCount}} 项待办</span></div><el-empty v-if="!pendingIntakes.length" description="今天没有待处理的用药任务"/><article v-for="i in pendingIntakes" :key="i.id" class="care-task"><div><strong>{{i.scheduledAt?.slice(11,16)}} {{i.drugName}}</strong><p>{{i.dosage}}</p><small v-if="lastActor(i.id)">{{lastActor(i.id)}}</small><small v-if="i.status==='SNOOZED'">将在 {{i.snoozeUntil}} 再次提醒</small></div><span class="medication-status" :data-medication-status="i.status"><svg v-if="i.status==='PENDING'" aria-hidden="true" viewBox="0 0 20 20" fill="none"><circle cx="10" cy="10" r="7.5"/><path d="M10 5.5V10l3 2"/></svg><svg v-else-if="i.status==='MISSED'" aria-hidden="true" viewBox="0 0 20 20" fill="none"><path d="M10 2.5 18 17H2Z M10 7v4 M10 14v.5"/></svg><svg v-else aria-hidden="true" viewBox="0 0 20 20" fill="none"><path d="M13 3a7.5 7.5 0 1 0 4 9 M12 3h6l-6 5h6"/></svg><span>{{i.nextAction ? medicationText(i.status) : statusText(i.status)}}</span></span><div v-if="!i.nextAction && ['PENDING','MISSED','SNOOZED'].includes(i.status)" class="task-actions"><el-button type="success" :disabled="busy" @click="openIntake(i)">{{mode==='FAMILY'?'代记已服':'我已服药'}}</el-button><el-button :disabled="busy" @click="intakeAction(i,'SNOOZED')">15 分钟后提醒</el-button><el-button :disabled="busy" @click="skipIntake(i)">跳过</el-button></div><router-link class="medication-typed-link" v-if="i.nextAction" :to="`/medication?patientId=${patientId}${i.executionId ? '&executionId='+i.executionId : ''}`">{{medicationText('intakeTitle')}}</router-link></article></section>
          <section class="care-card"><div class="care-card__heading"><h2>预约与照护任务</h2><span class="care-count">{{dueTasks.length}} 项待办</span></div><el-empty v-if="!dueTasks.length" description="近期没有待处理事项"/><article v-for="item in dueTasks" :key="item.id" class="care-task"><div><strong>{{item.title}}</strong><p>{{item.eventAt || '未设置时间'}}</p><small>负责人：{{memberName(item.assignedUserId)}} · 记录人：{{item.actorName||'家庭成员'}}</small><p>{{item.details?.note || item.details?.preparation}}</p></div><div class="task-actions"><template v-if="item.kind==='HANDOVER'"><p>{{handoverText(handoverLocked(item)?'sourceFrozen':'ordinaryUntracked')}}</p><el-button :disabled="busy || handoverLocked(item)" @click="arrangeHandover(item)">{{handoverText('arrangeHandover')}}</el-button></template><el-button v-if="!(item.kind==='APPOINTMENT' && item.visitFollowUpManaged)" :disabled="busy || handoverLocked(item)" type="primary" @click="action(item,'DONE')">完成</el-button><el-button :disabled="handoverLocked(item)" @click="open(item.kind,item)">查看</el-button></div></article></section></div>
        <section v-if="workflowIntakes.length" class="care-card"><h2>{{medicationText('intakeTitle')}}</h2><p>协作随访不计入旧服药/漏服汇总；未知事实或随访结束不表示已执行或安全。</p><article v-for="i in workflowIntakes" :key="i.id" class="care-task"><strong>{{i.drugName}}</strong><span role="status">{{medicationText(i.followUpState)}} · {{medicationText(i.followUpKind)}} · {{medicationText(i.status)}}</span><router-link class="medication-typed-link" :to="`/medication?patientId=${patientId}${i.executionId ? '&executionId='+i.executionId : ''}`">{{medicationText('intakeTitle')}}</router-link></article></section>
        <details class="care-history" :inert="refreshingToday" v-if="completedIntakes.length || completedCareTasks.length">
          <summary>已完成与历史记录 ({{ completedIntakes.length + completedCareTasks.length }})</summary>
          <section v-if="completedIntakes.length" class="care-card"><h2>今日用药记录</h2><article v-for="i in completedIntakes" :key="i.id" class="care-task"><div><strong>{{i.scheduledAt?.slice(11,16)}} {{i.drugName}}</strong><p>{{i.dosage}}</p><small v-if="lastActor(i.id)">{{lastActor(i.id)}}</small><small v-if="i.status==='SNOOZED'">将在 {{i.snoozeUntil}} 再次提醒</small></div><el-tag>{{i.nextAction ? medicationText(i.status) : statusText(i.status)}}</el-tag><router-link class="medication-typed-link" v-if="i.nextAction" :to="`/medication?patientId=${patientId}${i.executionId ? '&executionId='+i.executionId : ''}`">{{medicationText('intakeTitle')}}</router-link><div v-if="!i.nextAction && ['PENDING','MISSED','SNOOZED'].includes(i.status)" class="task-actions"><el-button type="success" :disabled="busy" @click="openIntake(i)">{{mode==='FAMILY'?'代记已服':'我已服药'}}</el-button><el-button :disabled="busy" @click="intakeAction(i,'SNOOZED')">15 分钟后提醒</el-button><el-button :disabled="busy" @click="skipIntake(i)">跳过</el-button></div></article></section>
          <section v-if="completedCareTasks.length" class="care-card"><h2>预约与照护任务历史</h2><article v-for="item in completedCareTasks" :key="item.id" class="care-task"><div><strong>{{ item.title }}</strong><p>{{ item.eventAt || '未设置时间' }}</p><small>记录人: {{ item.actorName || '家庭成员' }}</small><p>{{ item.details?.note || item.details?.preparation }}</p></div><el-tag>{{ statusText(item.status) }}<span v-if="item.visitFollowUpManaged"> · {{appointmentText(item.visitFollowUpAttendance)}}</span></el-tag><div class="task-actions"><el-button @click="open(item.kind, item)">查看</el-button></div></article></section>
        </details>
        <el-alert v-for="s in lowStocks" :key="s.id" :title="s.drugName + ' 剩余 ' + s.quantity + ' ' + s.unit + (s.estimatedDays != null ? '（约 ' + s.estimatedDays + ' 天），请安排补充。' : '，请检查库存。')" type="warning" :closable="false"/>
      </template>
        <section class="care-follow-up-region"><FollowUpList :patient-id="patientId" /><PlanTaskList :patient-id="patientId" :mode="mode" /></section>
              </template>
      </el-tab-pane>
      <el-tab-pane label="共同照护目标" name="goals"><CommonGoalPanel ref="goalPanel" :patient-id="patientId" :patient-name="selectedPatientName" :active="tab==='goals'" :locator="goalLocator" /></el-tab-pane>
      <el-tab-pane label="家庭交接与陪诊" name="assistance"><AssistancePanel ref="assistancePanel" :source-context="handoverSourceContext" :source-preview-only="handoverSourcePreviewOnly" @source-successor="prepareHandoverSuccessor" @source-freeze="handoverFrozenId=$event" @source-created="handoverCreated" @select-handover="selectHandoverRequest" :patient-id="patientId" :assistance-id="typedAssistanceMode ? assistanceLink?.assistanceId : null" :active="tab==='assistance'" /></el-tab-pane>
      <el-tab-pane label="预约" name="appointments" :disabled="!patientId"><template v-if="legacyAvailable">
        <div class="section-head"><h2>预约、复诊与陪诊</h2><el-button type="primary" @click="open('APPOINTMENT')">新增预约</el-button></div>
        <el-calendar v-model="calendarDate"><template #date-cell="{data}"><div class="calendar-cell"><span>{{data.day.slice(8)}}</span><button v-for="a in appointments.filter(x=>x.eventAt?.startsWith(data.day)&&x.status!=='CANCELLED')" :key="a.id" @click.stop="open('APPOINTMENT',a)">{{a.title}}</button></div></template></el-calendar>
        <el-table :data="appointments"><el-table-column label="时间" prop="eventAt" min-width="165"/><el-table-column label="预约事项" prop="title" min-width="150"/><el-table-column label="医院 / 科室" min-width="150"><template #default="{row}">{{row.details.hospital}} {{row.details.department}}</template></el-table-column><el-table-column label="陪诊人"><template #default="{row}">{{memberName(row.assignedUserId)}}</template></el-table-column><el-table-column label="状态"><template #default="{row}">{{statusText(row.status)}}<span v-if="row.visitFollowUpManaged"> · {{appointmentText(row.visitFollowUpAttendance)}}</span></template></el-table-column><el-table-column label="操作" min-width="190"><template #default="{row}"><el-button link @click="open('APPOINTMENT',row)">编辑 / 关联报告</el-button><el-button v-if="row.status==='OPEN' && !row.visitFollowUpManaged" link type="success" :disabled="busy" @click="action(row,'DONE')">完成</el-button><el-button v-if="row.status!=='CANCELLED' && !row.visitFollowUpManaged" link :disabled="busy" @click="action(row,'CANCELLED')">取消</el-button></template></el-table-column></el-table>
      </template></el-tab-pane>
      <el-tab-pane label="用药医嘱" name="orders" :disabled="!patientId || !legacyAvailable">
        <div class="section-head"><div><h2>遵循当前医嘱并保留每次变更</h2><p>请先添加药品，再录入医生用药指示和生效日期。</p></div><div><el-button @click="$router.push('/medication')">药品列表</el-button><el-button type="primary" @click="open('ORDER')">新增医嘱</el-button></div></div>
        <el-empty v-if="!orders.length" description="暂无医嘱版本"/>
        <article v-for="order in orders" :key="order.id" class="care-card order-card"><div class="section-head"><h3>{{order.title}}</h3><el-tag>{{statusText(order.status)}}</el-tag></div><p>{{drugName(order.details.medicationId)}} · {{order.details.startDate}} 起{{order.details.endDate?'，至 '+order.details.endDate:''}} · 医生：{{order.details.doctor||'未填写'}}</p><p v-if="order.details.action!=='STOP'">{{order.details.doses?.map(d=>d.time+' '+d.quantity+order.details.unit).join('; ')}} · {{daysText(order.details.repeatDays)}}</p><p v-else>该药品已停用。</p><p>{{order.details.instructions}}</p><div class="attachment-links"><a v-for="(a,i) in order.details.attachments||[]" :key="i" :href="a.dataUrl" :download="a.name">{{a.name}}</a></div><small>记录人：{{order.actorName}} · 版本 #{{order.id}}</small><div class="task-actions"><el-button @click="changeOrder(order,'CHANGE')">新增调整版本</el-button><el-button v-if="order.status==='ACTIVE'" @click="changeOrder(order,'STOP')">记录停药医嘱</el-button><el-button v-if="order.status==='SCHEDULED'" :disabled="busy" @click="action(order,'CANCELLED')">取消计划版本</el-button></div></article>
      </el-tab-pane>
      <el-tab-pane label="药品库存" name="stock" :disabled="!patientId">
        <StockWorkPanel ref="stockWorkPanel" @notification-review="stockNotificationPanel?.open($event)" :patient-id="patientId" :stock-id="typedStockMode ? stockLink?.stockId : null" :active="tab==='stock'" />
        <p class="stock-policy-help">{{ stockPolicyText('historical') }}</p>
        <template v-if="legacyAvailable">
        <div class="section-head"><h2>剩余药品</h2><el-button type="primary" @click="openStock()">设置或修正库存</el-button></div><p>单位需与医嘱一致。服药打卡会扣减医嘱中的数值剂量；确认时也可录入临时剂量。</p>
        <el-table :data="context.stocks||[]"><el-table-column :label="stockPolicyText('status')" min-width="220"><template #default="{row}"><StockNotificationStatus :policy="row.reminderPolicy" :stock-id="row.id" @review="stockNotificationPanel?.open($event)" /></template></el-table-column><el-table-column prop="drugName" label="药品" min-width="150"/><el-table-column label="剩余数量"><template #default="{row}">{{row.quantity==null?'—':row.quantity}} {{row.unit}} <el-tag v-if="row.low" type="warning">库存不足</el-tag></template></el-table-column><el-table-column label="预计可用天数"><template #default="{row}">{{row.estimatedDays==null?'未知或无法评估':row.estimatedDays+' 天'}}</template></el-table-column><el-table-column label="操作" min-width="180"><template #default="{row}"><el-button v-if="!row.workflow_version" link @click="purchase(row)">补充库存</el-button><el-button v-if="!row.workflow_version" link @click="openStock(row)">修正</el-button><el-button v-if="!row.workflow_version" link @click="showStockHistory(row)">历史</el-button></template></el-table-column></el-table>
        </template>
      </el-tab-pane>
      <el-tab-pane label="症状" name="symptoms" :disabled="!patientId || !legacyAvailable">
        <div class="section-head"><h2>跟踪症状出现时间与变化</h2><el-button type="primary" @click="open('SYMPTOM')">记录症状</el-button></div><el-select v-model="symptomFilter" clearable placeholder="选择症状查看历史"><el-option v-for="name in [...new Set(symptoms.map(s=>s.title))]" :key="name" :value="name"/></el-select>
        <article v-for="s in filteredSymptoms" :key="s.id" class="care-card"><div class="section-head"><h3>{{s.title}}</h3><span>{{s.eventAt}} · {{s.actorName}}</span></div><el-progress :percentage="Number(s.details.severity)*10" :format="()=>s.details.severity+'/10'"/><p>持续时间：{{s.details.duration||'未填写'}}；{{progressText(s.details.progress)}}；{{symptomChange(s)}}</p><p>{{s.details.context}}</p><p>{{s.details.response}}</p><el-button link @click="open('SYMPTOM',s)">编辑</el-button><el-button link @click="open('SYMPTOM',{...s,id:null,eventAt:null})">再次记录</el-button><el-popconfirm title="确认删除这条症状记录吗？" @confirm="removeItem(s)"><template #reference><el-button link type="danger">删除</el-button></template></el-popconfirm></article><el-empty v-if="!filteredSymptoms.length" description="暂无症状记录"/>
      </el-tab-pane>
      <el-tab-pane :label="questionText('title')" name="questions" :disabled="!patientId">
        <VisitQuestionPanel ref="questionPanel" :patient-id="patientId" :patient-name="selectedPatientName" :active="tab==='questions'" :locator="questionLocator" @ordinary="openOrdinaryQuestion" :can-handover="legacyAvailable" @handover="prepareQuestionHandover" />
        <section v-if="legacyAvailable && !typedNarrowMode && showOrdinaryContext" class="vq vq-card" aria-labelledby="ordinary-question-heading">
          <h3 id="ordinary-question-heading">{{ questionText('ordinaryContextTitle') }}</h3>
          <p v-if="questions.length">{{ questionText('ordinaryContextHelp') }}</p>
          <p v-if="ordinaryPageError" role="alert">{{ questionText('ordinaryContextError') }}</p><p v-if="ordinaryPageLoading" role="status" aria-live="polite">{{ questionText('loading') }}</p>
          <p v-if="!ordinaryPageError && !ordinaryPageLoading && !questions.length">{{ questionText('empty') }}</p>
          <article v-for="row in questions" :key="row.id" class="vq-card"><h4>{{ row.title }}</h4><p>{{ row.details?.description }}</p><p>{{ questionText(row.questionProjection?.answerOrigin || 'LEGACY_UNVERIFIED') }}</p><p>{{ row.details?.answer }}</p><p>{{ questionText('followUp') }}: {{ row.details?.followUp || questionText('noNext') }}</p><p v-if="row.questionProjection?.projectionBasis==='PRESERVED_NATIVE_SNAPSHOT'">{{ questionText('ordinaryContextSnapshot') }}</p><button type="button" @click="openContextQuestion(row)">{{ questionText('ordinaryContextEdit') }}</button></article>
          <div v-if="context.questionContinuation || ordinaryPageAdvanced" class="vq-actions">
            <button v-if="context.questionContinuation" type="button" :disabled="ordinaryPageLoading" @click="loadOrdinaryQuestions(context.questionContinuation)">{{ questionText('more') }}</button>
            <button type="button" :disabled="ordinaryPageLoading" @click="loadOrdinaryQuestions()">{{ questionText('first') }}</button>
          </div>
        </section>
      </el-tab-pane>
      <el-tab-pane label="家庭协作" name="family" :disabled="!patientId || !legacyAvailable">
        <div class="section-head"><h2>共享照护成员</h2><el-button v-if="canManage" type="primary" @click="invite">生成邀请码</el-button></div><p v-if="inviteCode" class="invite-code">邀请码（7 天内有效且仅可使用一次）：<strong>{{inviteCode}}</strong><el-button @click="copyInvite">复制</el-button></p>
        <el-table :data="context.members||[]"><el-table-column prop="name" label="姓名"/><el-table-column prop="username" label="账号"/><el-table-column prop="relationName" label="与患者关系"/><el-table-column label="操作"><template #default="{row}"><el-popconfirm v-if="canManage&&row.userId!==context.patient?.userId" title="确认将该账号移出共享照护吗？" @confirm="removeMember(row)"><template #reference><el-button link type="danger">移除</el-button></template></el-popconfirm></template></el-table-column></el-table>
        <div class="section-head"><h2>照护交接</h2><el-button @click="open('HANDOVER')">新增交接</el-button></div><article v-for="h in handovers" :key="h.id" class="care-card"><strong>{{h.title}}</strong><p>{{h.details.note}}</p><small>{{h.actorName}} 指派给 {{memberName(h.assignedUserId)}} · {{h.eventAt||'未设置截止时间'}} · {{statusText(h.status)}}</small><p>{{handoverText(handoverLocked(h)?'sourceFrozen':'ordinaryUntracked')}}</p><div class="task-actions"><el-button :disabled="busy || handoverLocked(h)" type="primary" @click="arrangeHandover(h)">{{handoverText('arrangeHandover')}}</el-button><el-button :disabled="handoverLocked(h)" @click="open('HANDOVER',h)">编辑</el-button><el-button v-if="h.status==='OPEN'" :disabled="busy || handoverLocked(h)" @click="action(h,'DONE')">完成</el-button></div></article>
        <h2>近期动态</h2><el-table :data="activities.slice(0,50)"><el-table-column prop="eventAt" label="时间"/><el-table-column prop="actorName" label="记录人"/><el-table-column prop="title" label="操作"/></el-table>
      </el-tab-pane>
      <el-tab-pane label="照护设置" name="settings" :disabled="!patientId || !legacyAvailable">
        <el-form label-position="top" style="max-width:650px"><h2>{{context.patient?.name}}的照护设置</h2><el-form-item label="逾期任务通知照护者"><el-select v-model="profile.escalationUserId" clearable placeholder="不发送额外跟进通知"><el-option v-for="m in context.members||[]" :key="m.userId" :value="m.userId" :label="m.name"/></el-select></el-form-item><el-form-item label="逾期多少分钟后通知照护者"><el-input-number v-model="profile.escalationMinutes" :min="15" :step="15"/></el-form-item><el-button type="primary" :loading="busy" @click="saveProfile">保存设置</el-button><el-button @click="$router.push('/settings/notifications')">通知渠道</el-button></el-form>
      </el-tab-pane>
      <el-tab-pane label="备份与恢复" name="backup"><FamilyBackupPanel v-if="!typedNarrowMode" :patient-id="patientId" :patient-name="selectedPatientName" @restored="reload"/></el-tab-pane>
    </el-tabs>
    <p v-if="patientId"><router-link class="medication-typed-link" :to="`/medication?patientId=${patientId}`">{{medicationText('intakeTitle')}}</router-link></p>

    <section class="care-appointment-region">
    <AppointmentSchedulePreview v-if="patientId && ['today','appointments'].includes(tab)" :patient-id="patientId" :inline="false" @open="row => appointmentPanel?.openSource(row)" />
    <AppointmentFollowUpPanel v-if="patientId && ['today','appointments'].includes(tab)" ref="appointmentPanel" :patient-id="patientId" @changed="reload" />
    </section>
    <StockNotificationPanel ref="stockNotificationPanel" :patient-id="patientId" :active="tab==='stock'" @changed="stockPolicyChanged" />
    <CareEntryDialog v-if="legacyAvailable || entryKind==='QUESTION'" v-model="entryVisible" :kind="entryKind" :row="entryRow" :patient-id="patientId" :patient-name="selectedPatientName" :members="context.members" :medications="context.medications" :reports="context.reports" :appointments="appointments" @saved="entrySaved"/>
    <el-dialog v-model="quickVisible" :close-on-click-modal="!measurementLocked" :close-on-press-escape="!measurementLocked" :show-close="!measurementLocked" title="记录血压 / 血糖" width="min(460px,94vw)"><p class="care-context">当前患者: <strong>{{ selectedPatientName || '—' }}</strong> · 档案 ID: {{ patientId }}</p><MeasurementWorkflowStatus :flow="measurementFlow" source-type="BP_SELF_MONITOR" @saved="quickReplaySaved" /><el-form class="measurement-entry-form" label-position="top" :disabled="busy || measurementLocked"><el-form-item label="收缩压 / 舒张压（mmHg）"><el-input v-model="quick.systolicBp" type="text" inputmode="decimal" /> / <el-input v-model="quick.diastolicBp" type="text" inputmode="decimal" /></el-form-item><el-form-item label="血糖（可选）"><el-input v-model="quick.bloodGlucose" type="text" inputmode="decimal" /></el-form-item><el-form-item :label="awText('unit')"><el-select v-model="quick.bgUnit" :placeholder="awText('chooseUnit')"><el-option label="mmol/L" value="mmol/L"/><el-option label="mg/dL" value="mg/dL"/></el-select></el-form-item><p v-if="previousPeriod==='After Meal'">{{awText('explicitPeriodHelp')}}</p><el-form-item label="测量时段"><el-select v-model="quick.measurePeriod" :placeholder="awText('choosePeriod')"><el-option label="空腹" value="Fasting"/><el-option label="餐后两小时" value="After Meal2h"/><el-option label="随机" value="Random"/></el-select></el-form-item><el-form-item label="备注"><el-input v-model="quick.remark"/></el-form-item><p>{{awText('newMeasurementHelp')}}</p><el-form-item :label="awText('wallTime')"><el-input v-model="quickWall" type="datetime-local" /></el-form-item><template v-if="measurementFlow.state.capabilityPhase==='enabled'"><el-form-item :label="awText('offset')"><el-input v-model="quickOffset" placeholder="+08:00" /><p>{{awText('offsetHelp')}}</p></el-form-item></template></el-form><template #footer><el-button :loading="busy" :disabled="measurementLocked || !['enabled','disabled'].includes(measurementFlow.state.capabilityPhase) || (measurementFlow.state.capabilityPhase==='enabled'&&!measurementFlow.state.capabilities?.canAdopt)" class="measurement-save" type="primary" @click="submitQuick">保存读数</el-button></template></el-dialog>
    <el-dialog v-model="intakeVisible" :title="mode==='FAMILY'?'为家庭成员记录服药':'确认本次服药'" width="min(460px,94vw)"><p class="care-context">当前患者: <strong>{{ selectedPatientName || '—' }}</strong> · 档案 ID: {{ patientId }}</p><p>{{selectedIntake?.drugName}} · {{selectedIntake?.dosage}}</p><el-form label-position="top"><el-form-item label="实际用量（可选，使用库存单位）"><el-input-number v-model="intakeQuantity" :min="0.001" :precision="3"/></el-form-item><p>留空时，仅在医嘱剂量单位与库存单位一致时自动扣减库存。</p></el-form><template #footer><el-button :loading="busy" type="success" @click="confirmIntake">确认已服</el-button></template></el-dialog>
    <el-dialog v-model="stockVisible" title="设置或修正库存" width="min(480px,94vw)"><p class="care-context">当前患者: <strong>{{ selectedPatientName || '—' }}</strong> · 档案 ID: {{ patientId }}</p><el-form label-position="top"><el-form-item label="药品"><el-select v-model="stockForm.medicationId" :disabled="!!stockForm.id"><el-option v-for="m in context.medications||[]" :key="m.id" :value="m.id" :label="m.drugName"/></el-select></el-form-item><el-form-item label="实际剩余数量"><el-input-number v-model="stockForm.quantity" :min="0" :precision="3"/></el-form-item><el-form-item label="单位（需与医嘱一致）"><el-input v-model="stockForm.unit"/></el-form-item><el-form-item label="剩余天数低于此值时提醒"><el-input-number v-model="stockForm.warningDays" :min="0"/></el-form-item><el-form-item label="或数量低于此值时提醒"><el-input-number v-model="stockForm.warningQuantity" :min="0"/></el-form-item></el-form><template #footer><el-button :loading="busy" type="primary" @click="submitStock">保存</el-button></template></el-dialog>
    <el-dialog v-model="historyVisible" title="库存历史" width="min(800px,94vw)"><el-table :data="stockHistory"><el-table-column prop="created_at" label="时间"/><el-table-column prop="quantity" label="数量变化"/><el-table-column prop="reason" label="原因"/><el-table-column prop="actor_name" label="记录人"/></el-table></el-dialog>
    <el-dialog v-model="joinVisible" title="加入共享照护" width="min(460px,94vw)"><p>请向该家庭成员记录的所有者索取邀请码。</p><el-input v-model="joinCode" placeholder="粘贴邀请码"/><el-input v-model="joinRelation" placeholder="你与患者的关系，例如：女儿" style="margin-top:14px"/><template #footer><el-button type="primary" :loading="busy" @click="join">加入</el-button></template></el-dialog>
  </section>
</template>
<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue'
import CommonGoalPanel from '@/components/common-care-goal/CommonGoalPanel.vue'
import { parseGoalRoute } from '@/utils/commonCareGoal'
import {measurementFits} from '@/utils/measurementNumbers';
import AssistancePanel from '@/components/family-assistance/AssistancePanel.vue';
import { useRoute, useRouter } from 'vue-router';
import { t as handoverText } from '@/utils/familyAssistanceCopy';
import { handoverId, typedHandoverSource, isOrdinaryHandover } from '@/utils/familyHandover';
import { captureAssistanceLoginRedirect } from '@/utils/assistanceLogin';
import VisitQuestionPanel from '@/components/visit-question/VisitQuestionPanel.vue'
import { parseQuestionRoute } from '@/api/visitQuestion'
import { questionText } from '@/utils/visitQuestionCopy'
import { parseStockRoute, parseAssistanceRoute } from '@/utils/workspaceAccess';
import {medicationText} from '@/utils/medicationExecutionCopy';
import StockWorkPanel from '@/components/stock-workflow/StockWorkPanel.vue';
import StockNotificationStatus from '@/components/stock-notification/StockNotificationStatus.vue';
import StockNotificationPanel from '@/components/stock-notification/StockNotificationPanel.vue';
import { stockNotificationText as stockPolicyText } from '@/utils/archiveStockNotificationCopy';
import {AUTH_STORAGE_KEYS,captureAuthSession,isAuthSessionCurrent} from '@/utils/authSession'
import {useAlertWorkflowNavigation} from '@/composables/useAlertWorkflowNavigation'
import {ref,reactive,computed,watch,onMounted,onUnmounted,nextTick} from 'vue'
import {ElMessage,ElMessageBox} from 'element-plus'
import {useCurrentPatient} from '@/composables/useCurrentPatient'
import * as api from '@/api/care'
import AppointmentFollowUpPanel from '@/components/visit-follow-up/AppointmentFollowUpPanel.vue'
import {appointmentText} from '@/utils/visitFollowUpCopy'
import AppointmentSchedulePreview from '@/components/visit-follow-up/AppointmentSchedulePreview.vue'
import CareEntryDialog from '@/components/CareEntryDialog.vue'
import FamilyBackupPanel from '@/components/FamilyBackupPanel.vue'
import FollowUpList from '@/components/alert-workflow/FollowUpList.vue'
import SourceMeasurementPanel from '@/components/alert-workflow/SourceMeasurementPanel.vue'
import MeasurementWorkflowStatus from '@/components/alert-workflow/MeasurementWorkflowStatus.vue'
import {useAlertWorkflow} from '@/composables/useAlertWorkflow'
import {measurementInstant,localOffset,currentWall} from '@/utils/alertWorkflowForms'
import {t as awText} from '@/utils/alertWorkflowCopy'
import PlanTaskList from '@/components/care-plan/PlanTaskList.vue'
import {localDateKey} from '@/utils/familyHealth'
const stockNotificationPanel=ref(null),stockWorkPanel=ref(null);
function stockPolicyChanged(update){if(Number(patientId.value)!==update.patientId||stockNotificationPanel.value?.ownsProjection(update)!==true)return;for(const row of context.value.stocks||[])if(Number(row.id)===update.stockId)row.reminderPolicy=update.policy;stockWorkPanel.value?.updateReminderPolicy(update)}
const router=useRouter(),assistancePanel=ref(null),handoverSourceContext=ref(null),handoverSourcePreviewOnly=ref(false),handoverFrozenId=ref(null);
const stockRoute=useRoute(),typedStockMode=ref(!!parseStockRoute(stockRoute.fullPath));
let handoverViewEpoch=0,handoverRouteEpoch=0;
let pendingHandoverSelection=null,removeHandoverSelectionGuard=null;
watch(()=>stockRoute.fullPath,()=>{handoverRouteEpoch++},{flush:'sync'});
const typedAssistanceMode=ref(!!parseAssistanceRoute(stockRoute.fullPath)),assistanceLink=computed(()=>parseAssistanceRoute(stockRoute.fullPath));
const typedQuestionMode=ref(!!parseQuestionRoute(stockRoute.fullPath)),questionLocator=computed(()=>parseQuestionRoute(stockRoute.fullPath)),questionPanel=ref(null);
const typedGoalMode=ref(!!parseGoalRoute(stockRoute.fullPath)),goalLocator=computed(()=>parseGoalRoute(stockRoute.fullPath)),goalPanel=ref(null);
const typedNarrowMode=computed(()=>typedStockMode.value||typedAssistanceMode.value||typedQuestionMode.value||typedGoalMode.value);
const stockLink=computed(()=>parseStockRoute(stockRoute.fullPath));
let hostReady=false;
const {currentPatientId:patientId,currentPatientName,setPatientList,patientList}=useCurrentPatient()
const measurementFlow=useAlertWorkflow(patientId),quickWall=ref(currentWall()),quickOffset=ref(localOffset())
useAlertWorkflowNavigation(measurementFlow)
const measurementLocked=computed(()=>['submitting','uncertain'].includes(measurementFlow.state.sourcePhase))
watch(patientId,()=>{quickWall.value=currentWall();quickOffset.value=localOffset();if(!typedNarrowMode.value)measurementFlow.loadCapabilities()},{immediate:true})
function readCarePreference(key, fallback = '') {
  try { return localStorage.getItem(key) || fallback } catch { return fallback }
}
const mode=ref(readCarePreference('care-mode','PATIENT')),senior=ref(readCarePreference('care-senior')==='true'),tab=ref(typedGoalMode.value?'goals':typedQuestionMode.value?'questions':typedAssistanceMode.value?'assistance':typedStockMode.value?'stock':'today'),home=ref([]),context=ref({}),legacyAvailable=ref(false),legacyError=ref(''),loading=ref(false),busy=ref(false)
watch(() => stockRoute.fullPath, path => {
  const goal = parseGoalRoute(path)
  if (goal) {
    // 先建立独立读取模式，不能让挂载或患者 watcher 短暂进入旧混载接口。
    typedGoalMode.value = true
    typedQuestionMode.value = false
    typedAssistanceMode.value = false
    typedStockMode.value = false
    if (hostReady) clearLegacy()
    tab.value = 'goals'
    return
  }
  const question = parseQuestionRoute(path)
  if (question) {
    typedQuestionMode.value = true
    typedAssistanceMode.value = false
    typedStockMode.value = false
    if (hostReady) clearLegacy()
    tab.value = 'questions'
    if (!question.invalid) patientId.value = question.patientId
    return
  }
  typedQuestionMode.value = false
  const assistance = parseAssistanceRoute(path)
  if (assistance) {
    handoverSourceContext.value = null
    typedAssistanceMode.value = true
    typedStockMode.value = false
    if (hostReady) clearLegacy()
    tab.value = 'assistance'
    patientId.value = assistance.patientId
    return
  }
  const link = parseStockRoute(path)
  if (link) {
    typedStockMode.value = true
    typedAssistanceMode.value = false
    if (hostReady) clearLegacy()
    tab.value = 'stock'
    patientId.value = link.patientId
    return
  }
  if (typedGoalMode.value && tab.value === 'goals') tab.value = 'today'
}, { immediate: true })
watch(handoverSourceContext,value=>{handoverViewEpoch++;if(!value)handoverSourcePreviewOnly.value=false},{flush:'sync'});
watch(tab, next => {
  handoverViewEpoch++;
  if(next!=='assistance')handoverSourceContext.value=null;
  if(next==='goals') {
    typedGoalMode.value = true
    typedQuestionMode.value = false
    typedAssistanceMode.value = false
    typedStockMode.value = false
    if (hostReady) clearLegacy()
    return
  }
  if (typedGoalMode.value) {
    typedGoalMode.value = false
    // 另一个独立入口已接管时，不先回落到旧首页读取。
    if (!typedNarrowMode.value) { measurementFlow.loadCapabilities(); reload() }
  }
  if (next !== 'questions' && typedQuestionMode.value) { typedQuestionMode.value = false; measurementFlow.loadCapabilities(); reload() }
  if (next !== 'assistance' && typedAssistanceMode.value) { typedAssistanceMode.value = false; measurementFlow.loadCapabilities(); reload() }
  if (next !== 'stock' && typedStockMode.value) { typedStockMode.value = false; measurementFlow.loadCapabilities(); reload() }
}, { flush: 'sync' })
const entryNeedsLegacy=ref(true),ordinaryPageLoading=ref(false),ordinaryPageError=ref(false)
const ordinaryPageAdvanced = ref(false)
const backgroundRefresh = ref(false)
// 后台轮询只暂停旧任务操作，保留当前列表和导航。手动刷新、首次进入和切换患者仍等待完整结果。
const refreshingToday = computed(() => loading.value && backgroundRefresh.value && legacyAvailable.value && tab.value === 'today')
const careTabs = ref(null), sectionPicker = ref(null), careOptions = ref(null)

function closeCareOptions(event) {
  if (!careOptions.value) return
  careOptions.value.open = false
  if (event.key === 'Escape') careOptions.value.querySelector('summary')?.focus()
}

// 只在栏目切换成功且导航已离开视口时定位。避免覆盖指引、弹窗以及用户在当前栏目的滚动位置。
watch(tab, () => {
  if (document.querySelector('.guide-target') || document.body.classList.contains('el-popup-parent--hidden')) return
  const target = sectionPicker.value?.offsetHeight ? sectionPicker.value : careTabs.value?.$el
  if (!target) return
  const bounds = target.getBoundingClientRect()
  const topbar = document.querySelector('.workspace-topbar')
  const top = topbar && getComputedStyle(topbar).position === 'sticky' ? topbar.getBoundingClientRect().bottom : 0
  const bottom = document.querySelector('.workspace-bottom-nav')?.getBoundingClientRect().top ?? window.innerHeight
  if (bounds.top < top || bounds.top >= bottom - 44) {
    window.scrollBy({ top: bounds.top - top - 12, behavior: 'instant' })
  }
}, { flush: 'post' })
const appointmentPanel=ref(null)
const entryVisible=ref(false),entryKind=ref('APPOINTMENT'),entryRow=ref(null),calendarDate=ref(new Date()),symptomFilter=ref('')
// 编辑器关闭或自身权限失效后，不在父页面保留已复制的正文。
watch(entryVisible, visible=>{if(!visible)entryRow.value=null},{flush:'sync'})
const previousPeriod=readCarePreference('care-measure-period');
const quickVisible=ref(false),quick=reactive({systolicBp:undefined,diastolicBp:undefined,bloodGlucose:undefined,bgUnit:'',measurePeriod:'',remark:''})
const intakeVisible=ref(false),selectedIntake=ref(null),intakeQuantity=ref(undefined),stockVisible=ref(false),stockForm=reactive({}),historyVisible=ref(false),stockHistory=ref([])
const joinVisible=ref(false),joinCode=ref(''),joinRelation=ref('家庭照护者'),inviteCode=ref(''),profile=reactive({escalationUserId:null,escalationMinutes:60})
const memberPicker = ref(null)
// 当前成员的完整姓名和档案编号只显示一次，候选项按档案编号去重，同名成员仍可分别选择。
const membersById = computed(() => new Map(home.value.map(member => [String(member.patient.id), member])))
const selectedMember = computed(() => membersById.value.get(String(patientId.value)))
const otherMembers = computed(() => Array.from(membersById.value.values()).filter(member => member !== selectedMember.value))
const selectedPatientName=computed(()=>{
  if(!patientId.value)return ''
  return currentPatientName.value || selectedMember.value?.patient.name
    || (context.value.patient?.id===patientId.value ? context.value.patient.name : '') || ''
})
const pendingMedicationCount=computed(()=>(context.value.intakes||[]).filter(i=>!i.nextAction && ['PENDING','MISSED','SNOOZED'].includes(i.status)).length)
const items=computed(()=>context.value.items||[]),byKind=kind=>computed(()=>items.value.filter(i=>i.kind===kind))
const appointments=byKind('APPOINTMENT'),orders=byKind('ORDER'),symptoms=byKind('SYMPTOM'),questions=byKind('QUESTION'),handovers=byKind('HANDOVER'),activities=byKind('ACTIVITY')
// 两个视图独立授权。仅在上方已展示普通问题、下方无数据且无需翻页时省去第二个空态。
const showOrdinaryContext = computed(() => {
  if (questions.value.length || ordinaryPageError.value || ordinaryPageLoading.value
      || context.value.questionContinuation || ordinaryPageAdvanced.value) return true
  const flow = questionPanel.value?.flow
  return !(flow?.state.legacy.phase === 'loaded' && flow.visibleLanes().includes('legacy'))
})
const appointmentById=computed(()=>{
  const index=new Map()
  for(const appointment of appointments.value){
    const id=appointment.id
    // Keep find's first strict match; Map would otherwise also match NaN.
    if(id===id&&!index.has(id))index.set(id,appointment)
  }
  return index
})
const activeIntakes=computed(()=>(context.value.intakes||[]).filter(i=>!i.nextAction && i.status!=='CANCELLED')),lowStocks=computed(()=>(context.value.stocks||[]).filter(s=>s.low))
const workflowIntakes=computed(()=>(context.value.intakes||[]).filter(i=>i.nextAction))
const pendingIntakes=computed(()=>(context.value.intakes||[]).filter(i=>!i.nextAction && ['PENDING','MISSED','SNOOZED'].includes(i.status)))
const completedIntakes=computed(()=>(context.value.intakes||[]).filter(i=>!i.nextAction && !['PENDING','MISSED','SNOOZED'].includes(i.status)))
const completedCareTasks=computed(()=>items.value.filter(i=>['APPOINTMENT','HANDOVER'].includes(i.kind)&&i.status!=='OPEN'))
const filteredSymptoms=computed(()=>symptoms.value.filter(s=>!symptomFilter.value||s.title===symptomFilter.value))
const dueTasks=computed(()=>items.value.filter(i=>['APPOINTMENT','HANDOVER'].includes(i.kind)&&i.status==='OPEN'&&(!i.eventAt||new Date(i.eventAt.replace(' ','T')).getTime()<Date.now()+7*86400000)))
const canManage=computed(()=>Number(localStorage.getItem('userId'))===context.value.patient?.userId||JSON.parse(localStorage.getItem('userRoleCodes')||'[]').includes('admin'))
watch(mode,v=>{try{localStorage.setItem('care-mode',v)}catch{/* Keep the live selection when storage is unavailable. */}})
watch(senior,v=>{
  document.body.classList.toggle('care-senior',v)
  try{localStorage.setItem('care-senior',v)}catch{/* Large text still applies for this visit. */}
},{immediate:true})
let generation=0, patientEpoch=0, historyRequest=0, inviteRequest=0, timer
let editorOperation=null, disposed=false
const editorVersions={quick:0,stock:0}
function invalidateEditor(kind) {
  editorVersions[kind]++
  if(editorOperation?.kind===kind){editorOperation=null;busy.value=false}
}
watch(quickVisible,()=>invalidateEditor('quick'),{flush:'sync'})
watch([quickWall,quickOffset],()=>invalidateEditor('quick'),{flush:'sync'})
watch(stockVisible,()=>invalidateEditor('stock'),{flush:'sync'})
async function reload(source){
  if (typedNarrowMode.value) return
  const v = ++generation
  backgroundRefresh.value = source === 'timer'
  loading.value=true;legacyError.value='';try{
  ordinaryPageAdvanced.value = false
  ordinaryPageError.value = false
  ordinaryPageLoading.value = false
  try{const r=await api.getCareHome();if(v!==generation)return;home.value=r.data||[];if(home.value.length&&!patientList.value.length)setPatientList(home.value.map(x=>({id:x.patient.id,patientName:x.patient.name})));if(!patientId.value&&home.value.length){patientId.value=home.value[0].patient.id;return}}catch(error){if(v!==generation)return;home.value=[]}
  if(patientId.value){const id=patientId.value;try{const c=await api.getCareContext(id);if(v!==generation||id!==patientId.value)return;context.value=c.data||{};legacyAvailable.value=true;const p=items.value.find(x=>x.kind==='PROFILE');Object.assign(profile,{escalationUserId:null,escalationMinutes:60},p?.details||{})}catch(error){if(v!==generation||id!==patientId.value)return;context.value={};legacyAvailable.value=false;if(entryVisible.value && entryNeedsLegacy.value){entryVisible.value=false;entryRow.value=null}if(measurementFlow.state.capabilityPhase!=='enabled'){quickVisible.value=false;resetQuick()}legacyError.value=Number(error?.response?.status||error?.code)===403?'其他照护模块受限；医生计划事项仍可独立使用。':'其他照护模块暂时无法加载；医生计划事项独立加载。'}}
}finally{if(v===generation)loading.value=false}}

function refreshToday() {
  if (document.hidden || tab.value !== 'today' || busy.value || loading.value
    || entryVisible.value || stockVisible.value || quickVisible.value || intakeVisible.value) return
  return reload('timer')
}
function closeMemberPicker() {
  if (!memberPicker.value) return
  memberPicker.value.open = false
  memberPicker.value.querySelector('summary')?.focus({ preventScroll: true })
}
function selectCarePatient(id) {
  const event=new Event('care-plan-before-context-change',{cancelable:true})
  window.dispatchEvent(event)
  if (event.defaultPrevented) return
  closeMemberPicker()
  patientId.value=id
}
function openQuick(){if(!measurementLocked.value){quickWall.value=currentWall();quickOffset.value=localOffset()}quickVisible.value=true}
async function quickReplaySaved(){resetQuick();quickVisible.value=false;await reload()}
function resetQuick() {
  Object.assign(quick, { systolicBp: undefined, diastolicBp: undefined, bloodGlucose: undefined, bgUnit: '', measurePeriod: '', remark: '' })
}
watch(patientId, () => {
  ordinaryPageAdvanced.value = false
  handoverSourceContext.value=null;handoverFrozenId.value=null
  generation++; patientEpoch++; historyRequest++; inviteRequest++
  invalidateEditor('quick'); invalidateEditor('stock')
  context.value = {}; ordinaryPageLoading.value=false;ordinaryPageError.value=false; legacyAvailable.value=false;legacyError.value=''; entryRow.value = null; selectedIntake.value = null
  entryVisible.value = false; quickVisible.value = false; intakeVisible.value = false; stockVisible.value = false
  historyVisible.value = false; stockHistory.value = []; inviteCode.value = ''; symptomFilter.value = ''
  Object.assign(profile, { escalationUserId: null, escalationMinutes: 60 })
  resetQuick()
  reload()
}, { flush: 'sync' })
function clearLegacy(){handoverSourceContext.value=null;handoverFrozenId.value=null;ordinaryPageLoading.value=false;ordinaryPageError.value=false;generation++;patientEpoch++;historyRequest++;inviteRequest++;invalidateEditor('quick');invalidateEditor('stock');home.value=[];context.value={};legacyAvailable.value=false;legacyError.value='';loading.value=false;entryVisible.value=false;entryRow.value=null;quickVisible.value=false;intakeVisible.value=false;selectedIntake.value=null;stockVisible.value=false;historyVisible.value=false;stockHistory.value=[];inviteCode.value='';resetQuick();Object.keys(stockForm).forEach(key=>delete stockForm[key])}
function measurementAuthStorage(event){if(event.key==null||AUTH_STORAGE_KEYS.includes(event.key))clearLegacy()}
hostReady=true;
onMounted(()=>{window.addEventListener('storage',measurementAuthStorage);window.addEventListener('auth-session-cleared',clearLegacy);window.addEventListener('auth-session-changed',clearLegacy);reload();timer=setInterval(refreshToday,60000)})
onUnmounted(()=>{window.removeEventListener('storage',measurementAuthStorage);window.removeEventListener('auth-session-cleared',clearLegacy);window.removeEventListener('auth-session-changed',clearLegacy);disposed=true;generation++;patientEpoch++;historyRequest++;inviteRequest++;invalidateEditor('quick');invalidateEditor('stock');clearInterval(timer)})
async function perform(operation){if(busy.value)return;busy.value=true;try{await operation();ElMessage.success('保存成功。');await reload()}finally{busy.value=false}}
async function pickSection(event) {
  const picker = event.target
  const next = picker.value
  // 先显示当前栏目，待确认离开和路由更新成功后再跟随 tab 切换。
  picker.value = tab.value
  selectCareTab(next)
}
function beforeCareTabLeave(next, previous){if(stockNotificationPanel.value?.protectNavigation()===false)return false;if(appointmentPanel.value?.protectNavigation()===false)return false;if(previous==='assistance'&&assistancePanel.value?.protectNavigation()===false)return false;if(previous==='goals'&&goalPanel.value?.protectNavigation()===false)return false;return previous!=='questions'||questionPanel.value?.protectNavigation()!==false}
function selectCareTab(next){if(beforeCareTabLeave(next,tab.value))tab.value=next}
// 只从旧接口当前可见、已保存的普通行进入；不借 B 写权限新增来源目录。
function handoverLocked(row){return row?.kind==='HANDOVER' && Number(row.id)===Number(handoverFrozenId.value)}
// 页面与子视图各自保留代次，离开再回来也不能重新接管已退役的跳转。
function captureHandoverView(){const flow=assistancePanel.value?.flow;return {epoch:handoverViewEpoch,routeEpoch:handoverRouteEpoch,flow,childEpoch:flow?.captureView()}}
function ownsHandoverView(view){return !disposed && view.epoch===handoverViewEpoch && view.flow===assistancePanel.value?.flow && (!view.flow || view.flow.ownsView(view.childEpoch))}
function ownsHandoverSelection(selection){
  return pendingHandoverSelection===selection && ownsHandoverView(selection.view) && selection.view.routeEpoch===handoverRouteEpoch && tab.value==='assistance' && selection.patientId===handoverId(patientId.value) && isAuthSessionCurrent(selection.auth) && selection.auth.actorId===localStorage.getItem('userId') && selection.view.flow.protectNavigation();
}
async function selectHandoverRequest(value){
  const id=handoverId(value?.assistanceId),pid=handoverId(value?.patientId),flow=assistancePanel.value?.flow;
  if(!id || !pid || pid!==handoverId(patientId.value) || disposed || tab.value!=='assistance' || !flow || !flow.protectNavigation())return;
  handoverViewEpoch++;
  const target=`/care?patientId=${pid}&assistanceId=${id}`;
  if(stockRoute.fullPath===target)return flow.open(id);
  const selection={target,patientId:pid,view:captureHandoverView(),navigationEpoch:captureAssistanceLoginRedirect(stockRoute.fullPath).epoch,auth:{...captureAuthSession(),actorId:localStorage.getItem('userId')}};
  pendingHandoverSelection=selection;
  // 全局菜单守卫可能等待权限读取；提交路由前再核所属视图，关闭或新选择后不能跳回。
  // 全局首步会递增导航代次；只拦本次旧跳转，不让卸载实例否决后来同址的新选择。
  if(!removeHandoverSelectionGuard)removeHandoverSelectionGuard=router.beforeResolve(to=>{const current=pendingHandoverSelection;if(current && to.fullPath===current.target && captureAssistanceLoginRedirect(stockRoute.fullPath).epoch===current.navigationEpoch+1 && !ownsHandoverSelection(current))return false;});
  try{return await router.replace(target);}
  finally{if(pendingHandoverSelection===selection)pendingHandoverSelection=null;if(!pendingHandoverSelection && removeHandoverSelectionGuard){removeHandoverSelectionGuard();removeHandoverSelectionGuard=null;}}
}
// 后继仍从已授权的当前普通详情进入同一来源上下文，不把子组件草稿当作新的权限。
function prepareHandoverSuccessor(value){
  const flow=assistancePanel.value?.flow,d=flow?.state.detail,id=handoverId(value?.assistanceId),careItemId=handoverId(value?.careItemId);
  if(!id || !careItemId || !handoverId(patientId.value) || disposed || tab.value!=='assistance' || !flow || !flow.protectNavigation() || !isOrdinaryHandover(d) || d.currentSource!==true || !['COMPLETED','CANCELLED','CLOSED_UNRESOLVED'].includes(d.state) || !flow.state.capabilities?.create || id!==handoverId(d.assistanceId) || careItemId!==handoverId(d.careItemId) || handoverId(d.patientId)!==handoverId(patientId.value))return;
  const source=typedHandoverSource({sourceKind:'CARE_ITEM',careItemId:d.careItemId,expectedNativeKind:'HANDOVER'});
  if(!source)return;
  handoverSourcePreviewOnly.value=true;handoverSourceContext.value=source;
}
async function arrangeHandover(row){
  if(!legacyAvailable.value || typedNarrowMode.value || !items.value.includes(row) || row.kind!=='HANDOVER' || Number(row.patientId)!==Number(patientId.value) || !handoverId(row.id) || handoverLocked(row))return
  if(!beforeCareTabLeave('assistance',tab.value))return
  handoverViewEpoch++;
  const view=captureHandoverView(),pid=patientId.value,auth={...captureAuthSession(),actorId:localStorage.getItem('userId')},source=typedHandoverSource({sourceKind:'CARE_ITEM',careItemId:row.id,expectedNativeKind:'HANDOVER'})
  // 本地来源草稿不写 URL；规范 /care 可通过异步菜单及 workspace guard。
  const canonical=stockRoute.fullPath!=='/care'
  if(canonical && await router.replace('/care'))return
  if(!ownsHandoverView(view) || handoverRouteEpoch!==view.routeEpoch+(canonical?1:0) || stockRoute.fullPath!=='/care' || pid!==patientId.value || !isAuthSessionCurrent(auth) || auth.actorId!==localStorage.getItem('userId') || !legacyAvailable.value || !items.value.includes(row))return
  entryVisible.value=false;entryRow.value=null;handoverSourcePreviewOnly.value=false;handoverSourceContext.value=source;tab.value='assistance'
}
async function handoverCreated(result){
  const view=captureHandoverView(),pid=patientId.value,auth={...captureAuthSession(),actorId:localStorage.getItem('userId')}
  // 成功后先撤掉旧修改入口，再重新读取旧列表；未知结果由 frozenId 保持禁用。
  context.value={...context.value,items:items.value.filter(row=>Number(row.id)!==Number(result.careItemId))}
  home.value=home.value.map(group=>({...group,items:(group.items||[]).filter(row=>Number(row.id)!==Number(result.careItemId))}))
  if(entryRow.value?.id===result.careItemId){entryVisible.value=false;entryRow.value=null}
  await reload()
  // 成功事实与旧行刷新保留；只有仍属于当前来源视图的回调可以更新路由。
  if(!ownsHandoverView(view) || view.routeEpoch!==handoverRouteEpoch || tab.value!=='assistance' || Number(handoverSourceContext.value?.careItemId)!==Number(result.careItemId) || pid!==patientId.value || !isAuthSessionCurrent(auth) || auth.actorId!==localStorage.getItem('userId'))return
  if(handoverId(result.assistanceId))await selectHandoverRequest({patientId:pid,assistanceId:result.assistanceId})
}
async function entrySaved(){await reload();if(entryKind.value==='QUESTION')await questionPanel.value?.refresh()}
function prepareQuestionHandover(row){if(legacyAvailable.value)open('HANDOVER',{title:row.followUp,details:{note:row.recordedAnswer||''},kind:'HANDOVER'})}
function openOrdinaryQuestion(row){
  if(!patientId.value)return
  entryKind.value='QUESTION';entryNeedsLegacy.value=false
  entryRow.value=row ? {id:row.questionId,patientId:row.patientId,kind:'QUESTION',title:row.title,questionProjection:row.managed ? {questionVersion:row.version,answerOrigin:row.answerOrigin,projectionBasis:'CURRENT_ORDINARY_NOTE'} : undefined,details:{description:row.description||'',answer:row.recordedAnswer||'',followUp:row.followUp||'',appointmentId:row.legacyAppointmentId??null}} : null
  entryVisible.value=true
}
async function open(kind,row){
  if(!patientId.value || handoverLocked(row))return
  if(kind==='QUESTION'){
    tab.value='questions';await nextTick()
    if(row?.id){openContextQuestion(row)}
    else { await questionPanel.value?.flow.loadCapabilities();if(questionPanel.value?.flow.state.availability==='READY')questionPanel.value.flow.begin('CREATE');else if(legacyAvailable.value||['DISABLED','ABSENT'].includes(questionPanel.value?.flow.state.availability))openOrdinaryQuestion() }
    return
  }
  entryNeedsLegacy.value=true;entryKind.value=kind;entryRow.value=row||null;entryVisible.value=true
}
// 普通投影已有独立服务器授权，不把 Q 权限拒绝当成此分支的授权或撤权。
function openContextQuestion(row) {
  if(typedNarrowMode.value || !legacyAvailable.value || !questions.value.includes(row) || Number(row.patientId)!==Number(patientId.value))return
  entryNeedsLegacy.value=true;entryKind.value='QUESTION';entryRow.value=row;entryVisible.value=true
}
async function loadOrdinaryQuestions(cursor=null) {
  if(typedNarrowMode.value || !legacyAvailable.value || ordinaryPageLoading.value || loading.value)return
  const epoch=generation,pid=patientId.value,auth={...captureAuthSession(),actorId:localStorage.getItem('userId')}
  const current=()=>epoch===generation && pid===patientId.value && isAuthSessionCurrent(auth) && auth.actorId===localStorage.getItem('userId') && !typedNarrowMode.value
  ordinaryPageLoading.value=true;ordinaryPageError.value=false
  try {
    const result=await api.getCareContext(pid,{questionLimit:25,...(cursor?{questionCursor:cursor}:{})},{expectedAuth:auth,visitQuestion:true})
    if(!current())return
    const data=result.data||{},rows=(data.items||[]).filter(row=>row.kind==='QUESTION')
    if(Number(data.patient?.id)!==Number(pid) || rows.some(row=>Number(row.patientId)!==Number(pid)))throw new Error('QUESTION_IDENTITY_INVALID')
    context.value={...context.value,items:[...items.value.filter(row=>row.kind!=='QUESTION'),...rows],questionContinuation:data.questionContinuation,questionPreviews:data.questionPreviews}
    // 仅成功加载后切换页码，末页没有下一页游标时仍然能回到首页。
    ordinaryPageAdvanced.value = Boolean(cursor)
  }catch(error){if(!current())return;ordinaryPageError.value=true;if([401,403].includes(Number(error?.response?.status||error?.code))){context.value={...context.value,items:items.value.filter(row=>row.kind!=='QUESTION'),questionContinuation:null};if(entryNeedsLegacy.value&&entryKind.value==='QUESTION'){entryVisible.value=false;entryRow.value=null}}}
  finally{if(current())ordinaryPageLoading.value=false}
}
function changeOrder(row,action){const data=JSON.parse(JSON.stringify(row));delete data.id;data.details.action=action;data.details.startDate=localDateKey();data.details.endDate=null;data.title=`${drugName(data.details.medicationId)}${action==='STOP'?'停药':'用药调整'}`;open('ORDER',data)}
async function action(row,status){if(row.kind==='APPOINTMENT'&&row.visitFollowUpManaged){await open('APPOINTMENT',row);return;}if(handoverLocked(row))return;await perform(()=>api.careAction(row.id,status))}
async function removeItem(row){if(handoverLocked(row))return;await perform(()=>api.deleteCareItem(row.id))}
async function saveEditor(kind, form, save, finish) {
  if(busy.value||!patientId.value||disposed)return
  const id=patientId.value,epoch=patientEpoch,editor=editorVersions[kind]
  const data={...form,patientId:id},draft=JSON.stringify(form),operation={kind}
  const current=()=>!disposed&&editorOperation===operation&&epoch===patientEpoch&&id===patientId.value&&editor===editorVersions[kind]
  editorOperation=operation;busy.value=true
  try{
    await save(data)
    if(!current()||JSON.stringify(form)!==draft)return
    finish(data)
    ElMessage.success('保存成功。')
    await reload()
  }catch(error){if(current()&&JSON.stringify(form)===draft)throw error}
  finally{if(editorOperation===operation){editorOperation=null;busy.value=false}}
}
async function submitQuick() {
  if(busy.value||measurementLocked.value)return
  if(!['enabled','disabled'].includes(measurementFlow.state.capabilityPhase)){ElMessage.warning(awText('capabilityUnknown'));return}
  try{
    const present=value=>value!==null&&value!==undefined&&String(value).trim()!=='',number=value=>present(value)&&Number.isFinite(Number(value));
    const bp=present(quick.systolicBp)||present(quick.diastolicBp),bg=present(quick.bloodGlucose);
    if((!bp&&!bg)||(bp&&(!number(quick.systolicBp)||!number(quick.diastolicBp)||Number(quick.systolicBp)<=0||Number(quick.diastolicBp)<=0))||(bg&&(!number(quick.bloodGlucose)||Number(quick.bloodGlucose)<=0||!['mmol/L','mg/dL'].includes(quick.bgUnit)||!['Fasting','After Meal2h','Random'].includes(quick.measurePeriod))))throw new Error('INPUT_REQUIRED');
    // 先校验用户输入，不让控件夹值或让数据库替它舍入。
    if(bp&&(!measurementFits(quick.systolicBp,10,0)||!measurementFits(quick.diastolicBp,10,0)||Number(quick.systolicBp)<40||Number(quick.systolicBp)>300||Number(quick.diastolicBp)<20||Number(quick.diastolicBp)>200))throw new Error('INPUT_REQUIRED');
    if(bg&&!measurementFits(quick.bloodGlucose,5,2))throw new Error('INPUT_REQUIRED');
    measurementInstant(quickWall.value,null,{localOnly:true});
    const data={...quick,measureType:bp?(bg?'BP_BG':'BP'):'BG',systolicBp:bp?Number(quick.systolicBp):null,diastolicBp:bp?Number(quick.diastolicBp):null,bloodGlucose:bg?Number(quick.bloodGlucose):null,bgUnit:bg?quick.bgUnit:null,measurePeriod:bg?quick.measurePeriod:null,recordDate:quickWall.value.slice(0,10),recordTime:quickWall.value.slice(11)};
    if(measurementFlow.state.capabilityPhase==='disabled'){await saveEditor('quick',quick,payload=>api.quickVitals({...data,patientId:payload.patientId}),()=>{resetQuick();quickVisible.value=false});return}
    data.occurredAt=measurementInstant(quickWall.value,quickOffset.value);
    const result=await measurementFlow.saveSource('BP_SELF_MONITOR',data);
    if(result.status==='succeeded'){ElMessage.success(awText('saved'));resetQuick();quickVisible.value=false;await reload()}
  }catch{ElMessage.error(awText('inputInvalid'))}
}

function openIntake(i){selectedIntake.value=i;intakeQuantity.value=undefined;intakeVisible.value=true}
async function confirmIntake(){await intakeAction(selectedIntake.value,'TAKEN','',intakeQuantity.value);intakeVisible.value=false}
async function intakeAction(i,status,reason='',quantity){await perform(()=>api.recordIntake(i.id,status,reason,quantity,mode.value==='FAMILY'?'FAMILY':'SELF'))}
async function skipIntake(i){const r=await ElMessageBox.prompt('请输入跳过原因','跳过本次服药').catch(()=>null);if(r)await intakeAction(i,'SKIPPED',r.value)}
function openStock(row){invalidateEditor('stock');Object.assign(stockForm,{id:null,medicationId:null,quantity:0,unit:'片',warningDays:7,warningQuantity:0},row?{id:row.id,medicationId:row.medication_id,quantity:Number(row.quantity),unit:row.unit,warningDays:row.warning_days,warningQuantity:Number(row.warning_quantity)}:{});stockVisible.value=true}
async function submitStock(){await saveEditor('stock',stockForm,data=>api.saveStock(data),()=>{stockVisible.value=false})}
async function purchase(row){const pid=patientId.value,r=await ElMessageBox.prompt(`要补充多少${row.unit}？`,row.drugName,{inputPattern:/^\d+(\.\d{1,3})?$/,inputErrorMessage:'请输入有效数值'}).catch(()=>null);if(r&&pid===patientId.value)await perform(()=>api.purchaseStock({patientId:pid,medicationId:row.medication_id,quantity:Number(r.value),reason:'补充库存'}))}
async function showStockHistory(row) {
  if (!patientId.value) return
  const epoch = patientEpoch, request = ++historyRequest
  const result = await api.getStockHistory(patientId.value, row.medication_id)
  if (epoch !== patientEpoch || request !== historyRequest) return
  stockHistory.value = result.data || []
  historyVisible.value = true
}
async function invite() {
  if (!patientId.value) return
  const epoch = patientEpoch, request = ++inviteRequest
  const result = await api.createCareInvite(patientId.value)
  if (epoch !== patientEpoch || request !== inviteRequest) return
  inviteCode.value = result.data
}
async function copyInvite(){try{await navigator.clipboard.writeText(inviteCode.value);ElMessage.success('邀请码已复制。')}catch{ElMessage.info('请手动选择并复制邀请码。')}}
async function join(){await perform(async()=>{const r=await api.joinCare(joinCode.value.trim(),joinRelation.value);joinVisible.value=false;patientId.value=r.data;window.dispatchEvent(new Event('care-patients-changed'))})}
async function removeMember(row){await perform(()=>api.removeCareMember(patientId.value,row.userId))}
async function saveProfile(){await perform(()=>api.saveCareItem({patientId:patientId.value,kind:'PROFILE',title:'照护设置',details:{...profile}}))}
function memberName(id){return context.value.members?.find(m=>m.userId===id)?.name||'未指定'}
function drugName(id){return context.value.medications?.find(m=>m.id===id)?.drugName||'药品'}
function lastActor(id){const a=context.value.actions?.find(x=>x.intake_id===id);return a?`${a.actor_name||'家庭成员'}${a.recorded_for==='FAMILY'?'为患者记录':'记录'}：${statusText(a.status)}`:''}
function pendingCount(p){return(p.intakes||[]).filter(i=>!i.nextAction && ['PENDING','MISSED','SNOOZED'].includes(i.status)).length+(p.items||[]).filter(i=>['APPOINTMENT','HANDOVER'].includes(i.kind)&&i.status==='OPEN').length}
function symptomChange(s){const previous=symptoms.value.filter(x=>x.title===s.title&&x.id!==s.id&&(x.eventAt||'')<(s.eventAt||'')).sort((a,b)=>(b.eventAt||'').localeCompare(a.eventAt||''))[0];if(!previous)return'首次记录';const diff=Number(s.details.severity)-Number(previous.details.severity);return diff===0?'与上次评分相同':`比上次${diff>0?'高':'低'} ${Math.abs(diff)} 分`}
const progressText=s=>({ONGOING:'症状持续',IMPROVED:'已有改善',RESOLVED:'已缓解'}[s]||'未填写')
const statusText=s=>({NO_SHOW:appointmentText('NO_SHOW'),OPEN:'待处理',DONE:'已完成',CANCELLED:'已取消',ACTIVE:'生效中',SCHEDULED:'已计划',STOPPED:'已停用',ANSWERED:'已答复',RESOLVED:'已解决',PENDING:'待服用',MISSED:'已漏服',SNOOZED:'已稍后提醒',TAKEN:'已服用',SKIPPED:'已跳过'}[s]||s)
const daysText=s=>String(s||'').split(',').map(x=>['','周一','周二','周三','周四','周五','周六','周日'][Number(x)]).join('、')
</script>
<style scoped>
.care-center > .workspace-page-heading :deep(.workspace-page-heading__copy) { flex-basis: 380px; }
.care-center > .workspace-page-heading :deep(.workspace-page-heading__actions) { flex: 0 1 auto; }
.care-follow-up-region, .care-appointment-region { margin-top: 22px; }
@media (max-width: 768px) { .care-center > .workspace-page-heading :deep(.workspace-page-heading__actions) { flex-basis: 100%; } }

.daily-care-intro { display: flex; align-items: flex-end; justify-content: space-between; flex-wrap: wrap; gap: 12px 24px; margin-bottom: 18px; }
.daily-care-intro h2 { margin: 0; color: var(--ink-950); font-size: 22px; font-weight: 650; }
.daily-care-intro > p { max-width: 46ch; margin: 0; color: var(--ink-500); line-height: 1.7; font-size: 14px; }
.daily-care-eyebrow { margin: 0 0 7px; color: var(--care-700); font-size: 12px; letter-spacing: .06em; }
.care-tabs :deep(.el-tabs__nav-wrap) { border-bottom: 1px solid var(--line); }
.quick-actions__primary { flex-grow: 1.5; }
.care-record-id { padding-left: 8px; border-left: 1px solid var(--line-strong); }

.medication-status{display:inline-flex;align-items:center;gap:6px;max-width:100%;box-sizing:border-box;padding:5px 8px;border:1px solid currentColor;border-radius:7px;font-size:1em;font-weight:600;line-height:1.5;overflow-wrap:anywhere}
.medication-status svg{width:18px;height:18px;flex:0 0 18px;stroke:currentColor;stroke-width:1.7;stroke-linecap:round;stroke-linejoin:round}
.medication-status[data-medication-status="PENDING"]{color:var(--info);background:var(--info-soft)}
.medication-status[data-medication-status="MISSED"]{color:var(--danger);background:var(--danger-soft)}
.medication-status[data-medication-status="SNOOZED"]{color:var(--warning);background:var(--warning-soft)}

.care-history{margin-bottom:20px;border:1px solid var(--line);border-radius:12px;padding:14px}.care-history>summary{min-height:44px;display:flex;align-items:center;gap:8px;cursor:pointer;font-weight:600;color:var(--care-700);overflow-wrap:anywhere}.care-history>summary:before{content:"+"}.care-history[open]>summary:before{content:"−"}.care-history>summary:focus-visible{outline:2px solid var(--care-700);outline-offset:3px}.care-history>.care-card{margin-top:12px}

.care-center { width: 100%; min-width: 0; padding: 24px var(--workspace-gutter) 32px; }
.care-context { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 10px; margin: 0; color: var(--ink-500); font-size: 14px; }
.care-context strong { min-width: 0; max-width: 100%; color: var(--ink-950); font-size: 16px; overflow-wrap: anywhere; }
.care-controls, .care-controls__utilities { display: flex; align-items: center; flex-wrap: wrap; gap: 16px; }
.care-controls { justify-content: flex-end; margin-bottom: 0; min-width: 0; max-width: 100%; }
.care-controls__utilities { min-width: 0; max-width: 100%; }
.care-controls :deep(.el-radio-button__inner) { min-height: 42px; display: inline-flex; align-items: center; padding: 10px 18px; font-size: 14px; }
.care-options { position: relative; }
.care-options summary { display: flex; align-items: center; gap: 8px; min-height: 44px; padding: 0 10px; color: var(--care-700); font-size: 14px; font-weight: 600; cursor: pointer; border-radius: 8px; list-style: none; }
.care-options summary::-webkit-details-marker { display: none; }
.care-options summary::after { content: '+'; font-size: 18px; }
.care-options[open] summary::after { content: '−'; }
.care-options summary:hover { background: var(--care-50); }
.care-options summary:focus-visible { outline: 2px solid var(--care-700); outline-offset: 2px; }
.care-toolbar { position: absolute; right: 0; top: calc(100% + 4px); z-index: 20; width: max-content; max-width: min(300px, 85vw); display: grid; gap: 8px; padding: 12px; background: var(--paper); border: 1px solid var(--line-strong); border-radius: 12px; box-shadow: 0 8px 24px #20342c14; }
.care-toolbar :deep(.el-button) { margin: 0; }
.family-pending { color: var(--ink-700); }
.family-picker { min-width: 0; max-width: 100%; }
.family-picker[open] { flex-basis: 100%; }
.family-picker summary { width: fit-content; min-height: 44px; padding: 10px 4px; cursor: pointer; font-weight: 600; line-height: 24px; color: var(--care-800); }
.family-choices { display: flex; flex-wrap: wrap; gap: 8px; }
.family-choices button {
  display: flex; align-items: center; flex-wrap: wrap; gap: 4px 8px; text-align: left;
  min-width: 0; min-height: 44px; max-width: min(100%, 360px); padding: 9px 12px;
  font: inherit; line-height: 1.5; color: inherit; background: var(--paper);
  border: 1px solid var(--line-strong); border-radius: 10px; cursor: pointer;
}
.family-choices button:hover { border-color: var(--care-600); background: var(--care-50); }
.family-picker :is(summary, button):focus-visible { outline: 2px solid var(--care-700); outline-offset: 2px; }
.care-center small { color: var(--ink-500); font-size: 14px; line-height: 1.55; }
.care-tabs { min-width: 0; background: transparent; border: 0; border-radius: 0; padding: 0; }
.care-tabs > :deep(.el-tabs__header) { margin-bottom: 0; }
.care-tabs > :deep(.el-tabs__content) { padding-top: 16px; }
.quick-actions { display: flex; flex-wrap: wrap; gap: 10px; margin: 0 0 20px; }
.quick-actions :deep(.el-button) { flex: 1; min-width: 150px; min-height: 56px; height: auto; margin: 0; padding: 12px; white-space: normal; line-height: 1.4; }
.quick-actions :deep(.el-button > span) { white-space: normal; }
.quick-actions__primary small { display: block; color: inherit; font-size: 13px; font-weight: 400; }
.care-columns { display: grid; grid-template-columns: repeat(2, minmax(0,1fr)); gap: 16px; align-items: start; }
.care-card { min-width: 0; padding: 18px; border: 1px solid var(--line); border-radius: 12px; margin-bottom: 16px; background: var(--paper); }
.care-card__heading { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px; padding-bottom: 14px; border-bottom: 1px solid var(--line); }
.care-card h2, .care-card h3 { margin: 0; font-size: 18px; line-height: 1.4; }
.care-count { padding: 4px 8px; border-radius: 6px; background: var(--care-50); color: var(--care-700); font-size: 13px; font-weight: 600; white-space: nowrap; }
.care-card p { margin: 6px 0; line-height: 1.65; }
.care-task { display: flex; flex-wrap: wrap; gap: 10px; align-items: flex-start; padding: 16px 0; border-bottom: 1px solid var(--line-soft); }
.care-task:last-child { padding-bottom: 0; border-bottom: 0; }
.care-task > div:first-child { flex: 1; min-width: min(180px,100%); }
.care-task strong { font-size: 16px; line-height: 1.5; overflow-wrap: anywhere; }
.care-task small { display: block; }
.task-actions, .attachment-links { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-top: 12px; }
.care-task > .task-actions { flex: 0 0 100%; margin-top: 0; }
.task-actions :deep(.el-button) { min-height: 44px; height: auto; margin: 0; padding: 10px 12px; white-space: normal; }
.task-actions :deep(.el-button > span) { white-space: normal; }
.section-head { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 12px; align-items: center; margin-bottom: 16px; }
.section-head > div { min-width: 0; overflow-wrap: anywhere; }
.section-head > div:last-child { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.section-head :deep(.el-button + .el-button) { margin-left: 0; }
.calendar-cell button { display: block; border: 0; background: var(--care-50); color: var(--care-700); padding: 3px; text-align: left; width: 100%; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; border-radius: 4px; margin-top: 4px; }
.invite-code { padding: 16px; background: var(--care-50); overflow-wrap: anywhere; }
.attachment-links { margin-block: 14px; }
.order-card small { display: block; }
@media (max-width: 1100px) { .care-columns { grid-template-columns: 1fr; } }
@media (max-width: 768px) {
  .care-center { padding: 18px 14px 24px; }
  .care-controls { gap: 10px; justify-content: flex-start; width: 100%; margin-bottom: 0; }
  .care-controls__utilities { gap: 12px; }
  .care-controls :deep(.el-radio-button__inner) { padding-inline: 14px; }
  .family-choices button { flex: 1 1 260px; }
  .care-tabs { padding: 0; }
  .quick-actions { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: 8px; margin-bottom: 16px; }
  .quick-actions :deep(.el-button) { min-width: 0; width: 100%; min-height: 48px; }
  .quick-actions__primary:only-child { grid-column: 1 / -1; }
  .care-center .daily-care-intro { margin: 0 0 10px; display: block; }
  .daily-care-intro h2 { font-size: 18px; }
  .care-center .daily-care-intro p { margin-top: 4px; font-size: 14px; }
  .care-center .care-controls { gap: 6px; }
  .care-center .care-tabs > :deep(.el-tabs__content) { padding-top: 0; }
  .care-card { padding: 14px; }
  .care-card h2 { font-size: 17px; }
  .section-head { align-items: flex-start; flex-direction: column; }
  .care-tabs :deep(.el-calendar__body) { padding: 0; }
  .care-tabs :deep(.el-calendar-day) { height: 85px; padding: 4px; }
}
@media (max-width: 480px) {
  .care-controls :deep(.el-radio-group) { width: 100%; }
  .care-controls :deep(.el-radio-button) { flex: 1; min-width: 0; }
  .care-controls :deep(.el-radio-button__inner) { width: 100%; justify-content: center; padding-inline: 6px; min-height: 44px; white-space: normal; line-height: 1.3; }
  .quick-actions :deep(.el-button > span) { min-width: 0; overflow-wrap: anywhere; }
  .care-controls__utilities { width: 100%; justify-content: space-between; }
}
.medication-typed-link{display:inline-flex;align-items:center;min-height:44px;max-width:100%;white-space:normal;overflow-wrap:anywhere;padding:4px 8px;box-sizing:border-box}
</style>

<style scoped>.measurement-save{min-height:44px}.measurement-entry-form :deep(.el-input__wrapper),.measurement-entry-form :deep(.el-select__wrapper),.measurement-entry-form :deep(.el-button){min-height:44px}.measurement-entry-form :deep(.el-input-number){max-width:100%;min-height:44px}.measurement-entry-form :deep(.el-form-item__label){height:auto;white-space:normal;overflow-wrap:anywhere}</style>
