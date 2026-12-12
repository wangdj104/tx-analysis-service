<template>
  <el-container class="dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
      <WorkspacePageHeader v-if="activeMenu !== 'ai'" :title="pageTitle" :description="pageSubtitle" eyebrow="Personal care · Records">
          <p class="record-patient-context">Record ID <strong>{{ currentPatientId ? currentPatientId : 'Select a patient' }}</strong></p>
          <template #actions>
            <div class="right">
          <TimeScopeFilter
            v-model:time-type="currentTimeType"
            v-model:time-value="currentTimeValue"
            :stack="isMobile"
            @dimension-change="onTimeTypeChange"
            @date-change="onTimeChange"
          />
        </div>
          </template>
        </WorkspacePageHeader>
        <SpecialtyCarePlans :patient-id="currentPatientId" plan-type="DIALYSIS" />

      <!-- dataentry -->
      <div v-show="activeMenu === 'data'" class="content-panel">
        <div class="toolbar">
          <el-button type="primary" @click="handleAdd">
            <el-icon><Plus /></el-icon>Add record
          </el-button>
          <DialysisTextImport :patient-id="currentPatientId" @saved="loadData"/>
          <el-button @click="loadData">
            <el-icon><Refresh /></el-icon>Refresh
          </el-button>
        </div>

        <div class="list-panel" v-loading="loading">
          <div class="list-panel-head">
            <div class="list-panel-title">
              <el-icon><Document /></el-icon>
              <span>Dialysis records</span>
              <span v-if="records.length" class="list-count">{{ records.length }} items</span>
              <span class="list-filter-tag">{{ listScopeLabel }}</span>
            </div>
          </div>

          <!-- Phoneendcardtablet -->
          <div v-if="isMobile" class="record-cards">
            <article
              v-for="(row, index) in records"
              :key="rowKey(row, index)"
              class="record-card"
              :class="[cardStatusClass(row.dehydrationStatus), { 'record-card--incomplete': row.recordType === 'INCOMPLETE' }]"
            >
              <div class="record-card-head">
                <div class="date-block">
                  <span class="date">{{ formatDateMain(row.recordDate) }}</span>
                  <span class="date-week">{{ formatDateWeek(row.recordDate) }}</span>
                </div>
                <el-tag v-if="row.recordType === 'INCOMPLETE'" type="info" size="small" effect="dark" round>Incomplete</el-tag>
                <el-tag v-else :type="dehydrationTagType(row.dehydrationStatus)" size="small" effect="dark" round>
                  {{ dehydrationLabel(row.dehydrationStatus) }}
                </el-tag>
              </div>
              <div class="record-highlight">
                <div class="hl-item">
                  <span class="hl-label">weight gain</span>
                  <span class="hl-value" :class="weightGainClass(row)">{{ formatNum(row.weightGain) }}<small>kg</small></span>
                </div>
                <div class="hl-item">
                  <span class="hl-label">ultrafiltration</span>
                  <span class="hl-value text-green">{{ formatNum(row.ufAmount) }}<small>kg</small></span>
                </div>
                <div class="hl-item">
                  <span class="hl-label">Blood Pressure</span>
                  <span class="bp-chip bp-chip--compact" :class="bpChipClass(row.systolicBp, row.diastolicBp)">
                    <span :class="bpSysClass(row.systolicBp)">{{ row.systolicBp ?? '-' }}</span>
                    <span class="bp-slash">/</span>
                    <span :class="bpDiaClass(row.diastolicBp)">{{ row.diastolicBp ?? '-' }}</span>
                  </span>
                </div>
              </div>
              <div class="record-grid">
                <div class="cell"><label>pre-dialysis</label><span :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.onWeight) }} kg</span></div>
                <div class="cell"><label>post-dialysis</label><span :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.offWeight) }} kg</span></div>
                <div class="cell"><label>Previous post-dialysis</label><span :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.lastOffWeight) }} kg</span></div>
                <div class="cell"><label>Dry Weight</label><span :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.dryWeight) }} kg</span></div>
                <div class="cell"><label>interval</label><span>{{ row.intervalDays ?? '-' }} days</span></div>
                <div class="cell"><label>Average daily weight gain</label><span :class="[dailyWeightGainClass(row), { 'muted': row.recordType === 'INCOMPLETE' }]">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.dailyWeightGain) }} kg</span></div>
              </div>
              <div class="record-actions">
                <el-button type="primary" plain size="small" @click="handleEdit(row)">Edit</el-button>
                <el-popconfirm title="Confirm deletion?" @confirm="handleDelete(row.id)">
                  <template #reference>
                    <el-button type="danger" plain size="small">Delete</el-button>
                  </template>
                </el-popconfirm>
              </div>
            </article>
            <div v-if="!loading && records.length === 0" class="list-empty-state">
              <el-empty :image-size="88">
                <template #description>
                  <p class="empty-title">No records for {{ listScopeLabel }}</p>
                  <p class="empty-hint">Switch to Year or View all to see more history.</p>
                </template>
                <div class="empty-actions">
                  <el-button size="small" @click="switchToYearFilter">View this year</el-button>
                  <el-button size="small" @click="loadAllRecords">View all</el-button>
                  <el-button type="primary" size="small" @click="handleAdd">Add record</el-button>
                </div>
              </el-empty>
            </div>
          </div>

          <!-- desktopendtablegrid -->
          <div v-else class="table-wrap">
            <el-table
              v-if="records.length > 0"
              :data="records"
              class="app-data-table app-data-table--wide app-data-table--fluid"
              style="width: 100%"
              :fit="true"
              :max-height="tableMaxHeight"
              stripe
              :row-key="rowKey"
            >
              <el-table-column v-if="dialysisColVisible('recordDate')" min-width="108">
                <template #header><span class="col-head">Date</span></template>
                <template #default="{ row }">
                  <div class="cell-date">
                    <span class="date-main">{{ row.recordDate }}</span>
                    <span class="date-sub">{{ formatDateWeek(row.recordDate) }}</span>
                  </div>
            </template>
          </el-table-column>
              <el-table-column v-if="dialysisColVisible('lastOffWeight')" min-width="76" align="right" class-name="col-weight">
                <template #header><span class="col-head col-head--right">Previous post-dialysis</span></template>
                <template #default="{ row }">
                  <span class="num-cell" :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.lastOffWeight) }}</span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('onWeight')" min-width="72" align="right" class-name="col-weight">
                <template #header><span class="col-head col-head--right">pre-dialysis</span></template>
                <template #default="{ row }">
                  <span class="num-cell" :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.onWeight) }}</span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('offWeight')" min-width="72" align="right" class-name="col-weight">
                <template #header><span class="col-head col-head--right">post-dialysis</span></template>
                <template #default="{ row }">
                  <span class="num-cell" :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.offWeight) }}</span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('dryWeight')" min-width="80" align="right" class-name="col-weight">
                <template #header><span class="col-head col-head--right">Dry Weight</span></template>
                <template #default="{ row }">
                  <span class="num-cell ref" :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.dryWeight) }}</span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('intervalDays')" min-width="64" align="center">
                <template #header><span class="col-head col-head--center">interval</span></template>
                <template #default="{ row }">
                  <span class="interval-badge">{{ row.intervalDays ?? '-' }} days</span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('weightGain')" min-width="68" align="right" class-name="col-fluid">
                <template #header><span class="col-head col-head--right">weight gain</span></template>
                <template #default="{ row }">
                  <span class="num-cell" :class="[weightGainClass(row), { 'muted': row.recordType === 'INCOMPLETE' }]">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.weightGain) }}</span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('ufAmount')" min-width="68" align="right" class-name="col-fluid">
                <template #header><span class="col-head col-head--right">ultrafiltration</span></template>
                <template #default="{ row }">
                  <span class="num-cell text-green" :class="{ 'muted': row.recordType === 'INCOMPLETE' }">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.ufAmount) }}</span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('bloodPressure')" min-width="96" align="center">
                <template #header>
                  <el-tooltip content="systolic 120–140, diastolic 70–90 for on target; exceedparthighlight in red" placement="top">
                    <span class="col-head col-head--center">Blood Pressure</span>
                  </el-tooltip>
                </template>
                <template #default="{ row }">
                  <span v-if="row.recordType === 'INCOMPLETE'" class="num-cell muted">-</span>
                  <span v-else class="bp-chip" :class="bpChipClass(row.systolicBp, row.diastolicBp)">
                    <span :class="bpSysClass(row.systolicBp)">{{ row.systolicBp ?? '-' }}</span>
                    <span class="bp-slash">/</span>
                    <span :class="bpDiaClass(row.diastolicBp)">{{ row.diastolicBp ?? '-' }}</span>
                  </span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('dailyWeightGain')" min-width="68" align="right">
                <template #header><span class="col-head col-head--right">Daily average</span></template>
                <template #default="{ row }">
                  <span class="num-cell" :class="[dailyWeightGainClass(row), { 'muted': row.recordType === 'INCOMPLETE' }]">{{ row.recordType === 'INCOMPLETE' ? '-' : formatNum(row.dailyWeightGain) }}</span>
                </template>
              </el-table-column>
              <el-table-column v-if="dialysisColVisible('dehydrationStatus')" min-width="88" align="center">
                <template #header><span class="col-head col-head--center">fluid removal</span></template>
                <template #default="{ row }">
                  <el-tag v-if="row.recordType === 'INCOMPLETE'" type="info" size="small" round effect="light">Incomplete</el-tag>
                  <el-tag v-else :type="dehydrationTagType(row.dehydrationStatus)" size="small" round effect="light">
                    {{ dehydrationLabel(row.dehydrationStatus) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column min-width="120" align="center" class-name="col-actions" fixed="right">
                <template #header>
                  <TableActionHeader
                    v-model="dialysisVisibleCols"
                    :columns="DIALYSIS_COLUMN_DEFS"
                    @reset="resetDialysisColumns"
                  />
                </template>
                <template #default="{ row }">
                  <div class="table-actions">
                    <el-button link type="primary" size="small" @click="handleEdit(row)">Edit</el-button>
                    <el-popconfirm title="Confirm deletion?" @confirm="handleDelete(row.id)">
                <template #reference>
                        <el-button link type="danger" size="small">Delete</el-button>
                </template>
              </el-popconfirm>
                  </div>
            </template>
          </el-table-column>
        </el-table>
            <div v-else-if="!loading" class="list-empty-state">
              <el-empty :image-size="96">
                <template #description>
                  <p class="empty-title">No records for {{ listScopeLabel }}</p>
                  <p class="empty-hint">Your records may be in another period. Try a wider date range.</p>
                </template>
                <div class="empty-actions">
                  <el-button size="small" @click="switchToYearFilter">View this year</el-button>
                  <el-button size="small" @click="loadAllRecords">View all</el-button>
                  <el-button type="primary" size="small" @click="handleAdd">Add record</el-button>
                </div>
              </el-empty>
            </div>
          </div>
        </div>
      </div>

      <!-- AI analysis -->
      <div v-if="activeMenu === 'ai'" v-loading="aiLoading" class="ai-page" :aria-busy="aiLoading">
        <el-alert title="AI analysis supports health management and does not replace a clinician’s diagnosis or treatment plan. Contact your care team promptly if you feel unwell." type="warning" :closable="false" show-icon class="ai-disclaimer" />
        <header class="ai-hero">
          <div class="ai-hero-top">
            <div class="ai-hero-brand">
              <div class="ai-hero-icon" aria-hidden="true">
                <el-icon :size="26"><Cpu /></el-icon>
              </div>
              <div class="ai-hero-copy">
                <h1 class="ai-hero-title">AI health analysis</h1>
                <p class="ai-hero-desc">Starting an analysis sends the selected patient’s dialysis and related health data to DeepSeek for a draft report.</p>
              </div>
            </div>
            <div class="ai-hero-filters">
              <TimeScopeFilter
                v-model:time-type="currentTimeType"
                v-model:time-value="currentTimeValue"
                :stack="isMobile"
                @dimension-change="onTimeTypeChange"
                @date-change="onTimeChange"
              />
            </div>
          </div>
          <div class="ai-hero-meta">
            <span class="ai-period-chip">
              <el-icon :size="14"><Calendar /></el-icon>
              {{ timeRangeLabel }}
            </span>
            <span v-if="currentPatientId" class="ai-model-badge">Record #{{ currentPatientId }}</span>
          </div>
        </header>

        <p v-if="!currentPatientId" role="status">Select a patient to start an analysis or view history.</p>
        <p v-else-if="!hasAiAccess()" role="status">AI analysis is unavailable for this account.</p>
        <section v-else class="ai-workspace">
          <div class="ai-toolbar">
            <div class="ai-toolbar-left">
              <span class="ai-toolbar-label">{{ showAiHistory ? 'Analysis history' : 'Analysis report' }}</span>
              <span v-if="!showAiHistory && currentAiResult" class="ai-toolbar-hint">Report generated. Save it or run a new analysis.</span>
            </div>
            <div class="ai-toolbar-actions">
              <el-button v-if="currentAiResult && !showAiHistory" type="success" :loading="aiSaving" @click="handleSaveAnalysis">
                Save analysis
              </el-button>
              <el-button :class="{ 'is-active': showAiHistory }" @click="toggleAiHistory" :disabled="aiLoading || aiSaving">
                {{ showAiHistory ? 'Back to analysis' : 'History' }}
              </el-button>
              <el-button type="primary" @click="loadAiAnalysis" :loading="aiLoading" :disabled="!canStartAi()">
                <el-icon class="el-icon--left"><Cpu /></el-icon>
                Start analysis
              </el-button>
            </div>
          </div>

          <div class="ai-body">
            <!-- Historylist -->
            <div v-if="showAiHistory" class="ai-history-panel">
              <p v-if="historyLoading" role="status">Loading saved analyses…</p>
              <div v-else-if="historyUnavailable" class="ai-history-empty">
                <el-button @click="loadAiHistory">Reload saved analyses</el-button>
              </div>
              <div v-else-if="aiHistory.length === 0" class="ai-history-empty">
                <el-empty description="No saved analyses">
                  <template #description>
                    <p class="ai-empty-title">No analysis history</p>
                    <p class="ai-empty-sub">After an analysis finishes, select “Save analysis” to view it here.</p>
                  </template>
                </el-empty>
              </div>
              <div v-else class="ai-history-list">
                <div
                  v-for="item in aiHistory"
                  :key="item.id"
                  class="ai-history-item"
                  @click="viewHistoryItem(item)"
                >
                  <div class="ai-history-left">
                    <span class="ai-history-period">{{ item.periodLabel || item.timeValue }}</span>
                    <span class="ai-history-time">{{ formatDateTime(item.createdAt) }}</span>
                  </div>
                  <div class="ai-history-right">
                    <div class="ai-history-tags">
                      <el-tag v-if="item.dwAdjustNeeded" :type="dwAdjustmentTagType(item.dwAdjustNeeded)" size="small">
                        {{ dwAdjustmentLabel(item.dwAdjustNeeded) }}
                      </el-tag>
                      <el-tag v-if="item.weightControlEval" :type="evalTagType(item.weightControlEval)" size="small">
                        Weight: {{ item.weightControlEval }}
                      </el-tag>
                      <el-tag v-if="item.dehydrationEval" :type="evalTagType(item.dehydrationEval)" size="small">
                        Fluid removal: {{ item.dehydrationEval }}
                      </el-tag>
                      <el-tag v-if="item.bpControlEval" :type="evalTagType(item.bpControlEval)" size="small">
                        Blood pressure: {{ item.bpControlEval }}
                      </el-tag>
                    </div>
                    <el-button link type="danger" size="small" @click.stop="handleDeleteAnalysis(item.id)">
                      <el-icon><Delete /></el-icon>
                    </el-button>
                  </div>
                </div>
              </div>
            </div>

            <!-- analysisresultdisplay -->
            <template v-else>
              <div v-if="aiResult" class="ai-content" v-html="formatAiResult(aiResult)" />
              <div v-else class="ai-empty-state">
                <div class="ai-empty-visual" aria-hidden="true">
                  <div class="ai-empty-orbit"></div>
                  <div class="ai-empty-core">
                    <el-icon :size="36"><Cpu /></el-icon>
                  </div>
                </div>
                <h3 class="ai-empty-heading">Ready to start AI-assisted analysis</h3>
                <p class="ai-empty-text">Select a time range above, then choose “Start analysis” to generate fluid removal, weight, and dry weight guidance for review.</p>
                <ul class="ai-empty-features">
                  <li><el-icon :size="16"><TrendCharts /></el-icon><span>Review weight gain and ultrafiltration trends</span></li>
                  <li><el-icon :size="16"><ScaleToOriginal /></el-icon><span>Dry weight adjustment guidance</span></li>
                  <li><el-icon :size="16"><Document /></el-icon><span>Save analyses for later comparison</span></li>
                </ul>
                <el-button type="primary" size="large" @click="loadAiAnalysis" :loading="aiLoading" :disabled="!canStartAi()">
                  Analyze now
                </el-button>
              </div>
            </template>
          </div>
        </section>
      </div>

      <!-- Trend Analysis -->
      <div v-show="activeMenu === 'analysis'" class="analysis-page" v-loading="chartLoading">
        <template v-if="statsHero">
          <div class="analysis-hero">
            <div class="hero-left">
              <p class="hero-eyebrow">{{ timeRangeLabel }}</p>
              <div class="hero-count-row">
                <span class="hero-count">{{ statsHero.totalCount }}</span>
                <span class="hero-count-unit">dialysis sessions</span>
              </div>
              <div class="hero-quick">
                <div class="hero-quick-item">
                  <span class="q-label">Average weight gain</span>
                  <span class="q-value">{{ statsHero.avgGain }} <small>kg</small></span>
                </div>
                <div class="hero-quick-item">
                  <span class="q-label">Average ultrafiltration</span>
                  <span class="q-value">{{ statsHero.avgUf }} <small>kg</small></span>
                </div>
              </div>
            </div>
            <div v-if="statsHero.matchRate != null" class="hero-ring-wrap">
              <div
                class="hero-ring"
                :style="{ '--progress': statsHero.matchRate }"
                :class="matchRateLevel"
              >
                <div class="hero-ring-inner">
                  <span class="ring-num">{{ statsHero.matchRate }}%</span>
                  <span class="ring-label">Ultrafiltration on target</span>
                </div>
              </div>
              <p class="ring-sub">On target in {{ statsHero.matchCount }} sessions</p>
            </div>
            <span v-else class="ring-sub">No sessions with an assessed ultrafiltration status</span>
            <div class="hero-status">
              <div class="status-pill danger" v-if="statsHero.tooMuch > 0">
                <span class="pill-num">{{ statsHero.tooMuch }}</span>
                <span class="pill-txt">Excessive ultrafiltration</span>
              </div>
              <div class="status-pill warning" v-if="statsHero.insufficient > 0">
                <span class="pill-num">{{ statsHero.insufficient }}</span>
                <span class="pill-txt">Insufficient ultrafiltration</span>
              </div>
              <div class="status-pill ok" v-if="statsHero.tooMuch === 0 && statsHero.insufficient === 0 && statsHero.matchCount > 0">
                <span class="pill-txt">Fluid removal status is good</span>
              </div>
            </div>
          </div>

          <div v-if="insightTags.length" class="insight-strip">
            <span v-for="tag in insightTags" :key="tag.text" class="insight-chip" :class="'chip-' + tag.type">
              {{ tag.text }}
            </span>
          </div>

          <div class="metric-groups">
            <section v-for="group in statGroups" :key="group.title" class="metric-group">
              <h3 class="group-title">
                <el-icon><component :is="group.icon" /></el-icon>
                {{ group.title }}
              </h3>
              <div class="metric-grid">
                <div
                  v-for="item in group.items"
                  :key="item.label"
                  class="metric-cell"
                  :class="'level-' + (item.level || 'normal')"
                >
                  <span class="cell-label">{{ item.label }}</span>
                  <span v-if="item.hint" class="cell-hint">{{ item.hint }}</span>
                  <span class="cell-value">
                    {{ item.value }}<small v-if="item.unit">{{ item.unit }}</small>
                  </span>
                </div>
              </div>
            </section>
          </div>
        </template>

        <div v-else-if="!chartLoading" class="analysis-empty">
          <el-empty description="No data in this period">
            <el-button type="primary" @click="goToDataEntry">Add data</el-button>
          </el-empty>
        </div>

        <div class="charts-block">
          <div class="block-title-row">
            <h2 class="block-title">Trend charts</h2>
            <div class="block-title-actions">
              <el-button v-if="hasChartData" size="small" @click="handleExportData">
                <el-icon><Download /></el-icon>Export data
              </el-button>
              <el-button v-if="hasChartData" size="small" @click="downloadAllCharts">
                <el-icon><Picture /></el-icon>Download all charts
              </el-button>
            </div>
          </div>
          <p v-if="hasChartData" class="chart-coverage">
              <strong>Dialysis records</strong>
              <span>{{ chartDates[0] }} – {{ chartDates[chartDates.length - 1] }}</span>
              <span>{{ chartDates.length }} sessions · {{ pairedPressureCount }} with both blood pressure values</span>
            </p>
            <p v-if="!hasChartData" class="block-hint">Add dialysis records to display weight, weight gain, and blood pressure trends.</p>

          <div v-if="hasChartData" class="chart-panel chart-panel--full chart-panel--overview">
            <div class="chart-panel-head">
              <span class="dot dot-blue"></span>
              <span>Weight and weight gain threshold trends</span>
            </div>
            <div class="chart-body chart-body--overview">
              <v-chart class="chart" :option="weightOverviewChartOption" autoresize />
            </div>
          </div>

          <el-row :gutter="12">
          <el-col :xs="24" :md="12">
              <div class="chart-panel">
                <div class="chart-panel-head">
                  <span class="dot dot-blue"></span>
                  <span>Pre-dialysis weight trend</span>
                </div>
                <div class="chart-body">
                  <v-chart v-if="hasChartData" class="chart" :option="onWeightChartOption" autoresize />
                  <div v-else class="chart-placeholder"><el-icon :size="40"><TrendCharts /></el-icon><span>No data</span></div>
                </div>
              </div>
          </el-col>
          <el-col :xs="24" :md="12">
              <div class="chart-panel">
                <div class="chart-panel-head">
                  <span class="dot dot-green"></span>
                  <span>Post-dialysis weight trend</span>
                </div>
                <div class="chart-body">
                  <v-chart v-if="hasChartData" class="chart" :option="offWeightChartOption" autoresize />
                  <div v-else class="chart-placeholder"><el-icon :size="40"><TrendCharts /></el-icon><span>No data</span></div>
                </div>
              </div>
          </el-col>
        </el-row>

          <el-row :gutter="12">
          <el-col :xs="24" :md="12">
              <div class="chart-panel">
                <div class="chart-panel-head">
                  <span class="dot dot-cyan"></span>
                  <span>interdialytic weight gain / ultrafiltration volume</span>
                </div>
                <div class="chart-body">
                  <v-chart v-if="hasChartData" class="chart" :option="ufChartOption" autoresize />
                  <div v-else class="chart-placeholder"><el-icon :size="40"><Drizzling /></el-icon><span>No data</span></div>
                </div>
              </div>
          </el-col>
          <el-col :xs="24" :md="12">
              <div class="chart-panel">
                <div class="chart-panel-head">
                  <span class="dot dot-purple"></span>
                  <span>Average daily weight gain</span>
                </div>
                <div class="chart-body">
                  <v-chart v-if="hasChartData" class="chart" :option="dailyGainChartOption" autoresize />
                  <div v-else class="chart-placeholder"><el-icon :size="40"><Sunrise /></el-icon><span>No data</span></div>
                </div>
              </div>
          </el-col>
        </el-row>

          <el-row :gutter="12">
          <el-col :xs="24" :md="12">
              <div class="chart-panel">
                <div class="chart-panel-head">
                  <span class="dot dot-red"></span>
                  <span>Blood pressure trend</span>
                </div>
                <div class="chart-body">
                  <v-chart v-if="hasChartData" class="chart" :option="bpChartOption" autoresize />
                  <div v-else class="chart-placeholder"><el-icon :size="40"><Monitor /></el-icon><span>No data</span></div>
                </div>
              </div>
          </el-col>
            <el-col :xs="24" :md="12">
              <div class="chart-panel">
                <div class="chart-panel-head">
                  <span class="dot dot-amber"></span>
                  <span>Ultrafiltration status distribution</span>
                </div>
                <div class="chart-body">
                  <v-chart v-if="hasChartData && statsHero?.matchRate != null" class="chart" :option="dehydrationPieOption" autoresize />
                  <div v-else class="chart-placeholder"><el-icon :size="40"><DataAnalysis /></el-icon><span>No data</span></div>
                </div>
              </div>
          </el-col>
        </el-row>

          <div v-if="monthlyStats.length" class="chart-panel chart-panel--full">
            <div class="chart-panel-head">
              <span class="dot dot-blue"></span>
              <span>Monthly Average interdialytic weight gain / ultrafiltration volume</span>
            </div>
            <div class="chart-body">
              <v-chart class="chart" :option="monthlyChartOption" autoresize />
            </div>
          </div>
        </div>
      </div>

      </div>

    <!-- Add/Editdialog -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" :width="isMobile ? '92%' : '560px'" destroy-on-close>
      <el-form :model="form" :disabled="formSaving" :label-width="isMobile ? 'auto' : '130px'" :label-position="isMobile ? 'top' : 'right'" :rules="rules" ref="formRef">
        <el-form-item label="Patient">
          <el-select v-model="form.patientId" :disabled="isEdit || formSaving" placeholder="Select a patient" filterable style="width:100%">
            <el-option v-for="patient in patientList" :key="patient.id" :label="`${patient.patientName || patient.name} · Record #${patient.id}`" :value="patient.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="Dialysis Date" prop="recordDate">
          <el-date-picker v-model="form.recordDate" type="date" value-format="YYYY-MM-DD" placeholder="Select a date" style="width:100%" />
        </el-form-item>
        <el-form-item label="Interval (days)" prop="intervalDays">
          <div class="interval-field">
            <el-input-number
              v-model="form.intervalDays"
              :min="1"
              :max="365"
              :precision="0"
              controls-position="right"
              placeholder="Leave blank to calculate automatically"
              class="interval-input"
            />
            <el-button link type="primary" @click="form.intervalDays = null">Calculate automatically</el-button>
          </div>
          <p class="form-tip">Leave blank or select “Calculate automatically” to estimate the interval from the previous dialysis date.</p>
        </el-form-item>
        <el-form-item label="Previous post-dialysis weight (kg)">
          <el-input-number v-model="form.lastOffWeight" :precision="2" :step="0.01" style="width:100%" />
        </el-form-item>
        <el-form-item label="Current pre-dialysis weight (kg)" prop="onWeight">
          <el-input-number v-model="form.onWeight" :precision="2" :step="0.01" style="width:100%" />
        </el-form-item>
        <el-form-item label="Current post-dialysis weight (kg)" prop="offWeight">
          <el-input-number v-model="form.offWeight" :precision="2" :step="0.01" style="width:100%" />
        </el-form-item>
        <el-form-item label="Systolic blood pressure">
          <el-input-number v-model="form.systolicBp" :min="0" style="width:100%" />
        </el-form-item>
        <el-form-item label="Diastolic blood pressure">
          <el-input-number v-model="form.diastolicBp" :min="0" style="width:100%" />
        </el-form-item>
        <el-form-item label="Session duration (min)">
          <el-input-number v-model="form.sessionMinutes" :min="30" :max="1440" :step="15" style="width:100%" />
        </el-form-item>
        <el-form-item label="Kt/V">
          <el-input-number v-model="form.ktv" :min="0" :max="10" :precision="2" :step="0.1" style="width:100%" />
        </el-form-item>
        <el-form-item label="URR (%)">
          <el-input-number v-model="form.urr" :min="0" :max="100" :precision="1" :step="1" style="width:100%" />
        </el-form-item>
        <el-form-item label="Vascular access note">
          <el-input v-model="form.accessIssue" maxlength="255" placeholder="Leave blank when no access issue was observed" />
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="form.isIncomplete" label="Incomplete record (estimated or partially missing data)" />
        </el-form-item>
        <el-form-item label="Notes" v-if="form.isIncomplete">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="Explain what is missing or estimated and why" />
        </el-form-item>
        <div v-if="dialogVisible" class="form-preview" :class="'form-preview--' + formPreview.level">
          <div class="form-preview__head">
            <span class="form-preview__title">Real-time check</span>
            <span class="form-preview__status">{{ formPreview.statusText }}</span>
          </div>
          <div class="form-preview__grid">
            <div class="form-preview__item">
              <span>weight gain</span>
              <strong>{{ formPreview.weightGain }}</strong>
            </div>
            <div class="form-preview__item">
              <span>ultrafiltration</span>
              <strong>{{ formPreview.ufAmount }}</strong>
            </div>
            <div class="form-preview__item">
              <span>Average daily weight gain</span>
              <strong>{{ formPreview.dailyGain }}</strong>
            </div>
            <div class="form-preview__item">
              <span>3% / 5% threshold</span>
              <strong>{{ formPreview.thresholdText }}</strong>
            </div>
          </div>
          <p class="form-preview__hint">{{ formPreview.hint }}</p>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">Cancel</el-button>
        <el-button type="primary" :loading="formSaving" @click="submitForm">Save</el-button>
      </template>
    </el-dialog>

  </el-main>
</el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import SpecialtyCarePlans from '@/components/care-plan/SpecialtyCarePlans.vue'
import DOMPurify from 'dompurify';
import { ref, reactive, computed, onMounted, onUnmounted, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { use } from 'echarts/core';
import { CanvasRenderer } from 'echarts/renderers';
import { LineChart as EchartsLineChart, BarChart as EchartsBarChart, PieChart as EchartsPieChart } from 'echarts/charts';
import {
  GridComponent, TooltipComponent, LegendComponent, TitleComponent,
  ToolboxComponent, DataZoomComponent
} from 'echarts/components';
import VChart from '@/components/HealthChart.vue';
import html2canvas from 'html2canvas';
import {
  listRecords, saveRecord, updateRecord, deleteRecord, getStats, getChartData
} from '@/api/dialysis.js';
import { getPatientNames } from '@/api/patient';
import { useCurrentPatient } from '@/composables/useCurrentPatient';
import { readPermissionCache } from '@/utils/authSession';
import { canAccessWorkspace } from '@/utils/workspaceAccess';
import { analyzeDialysis, saveAnalysis, listHistory, deleteAnalysis } from '@/api/ai.js';
import DialysisTextImport from '@/components/DialysisTextImport.vue';
import TimeScopeFilter from '@/components/TimeScopeFilter.vue';
import TableActionHeader from '@/components/TableActionHeader.vue';
import { useTableColumns } from '@/composables/useTableColumns';

const DIALYSIS_COLUMN_DEFS = [
  { key: 'recordDate', label: 'Date' },
  { key: 'lastOffWeight', label: 'Previous post-dialysis', default: false },
  { key: 'onWeight', label: 'pre-dialysis' },
  { key: 'offWeight', label: 'post-dialysis' },
  { key: 'dryWeight', label: 'Dry Weight' },
  { key: 'intervalDays', label: 'interval', default: false },
  { key: 'weightGain', label: 'weight gain' },
  { key: 'ufAmount', label: 'ultrafiltration' },
  { key: 'bloodPressure', label: 'Blood Pressure' },
  { key: 'dailyWeightGain', label: 'Daily average', default: false },
  { key: 'dehydrationStatus', label: 'fluid removal' }
];
const { visibleKeys: dialysisVisibleCols, isVisible: dialysisColVisible, resetColumns: resetDialysisColumns } =
  useTableColumns('dialysis-record-list', DIALYSIS_COLUMN_DEFS);

use([
  CanvasRenderer, EchartsLineChart, EchartsBarChart, EchartsPieChart,
  GridComponent, TooltipComponent, LegendComponent, TitleComponent,
  ToolboxComponent, DataZoomComponent
]);

const router = useRouter();
const route = useRoute();

const activeMenu = ref('data');
const loading = ref(false);
const chartLoading = ref(false);
const records = ref([]);
const dialogVisible = ref(false);
const dialogTitle = ref('Add dialysis record');
const formRef = ref(null);
const isEdit = ref(false);
const formSaving = ref(false);
const aiSaving = ref(false);

const { currentPatientId } = useCurrentPatient();
const patientList = ref([]);

// Time dimension
const currentTimeType = ref('month');
const currentTimeValue = ref('');

// Phoneendfitconfigure
const isMobile = ref(false);

// AI analysis
const aiLoading = ref(false);
const aiResult = ref('');
const currentAiResult = ref(null);
const aiHistory = ref([]);
const showAiHistory = ref(false);
const historyLoading = ref(false);
const historyUnavailable = ref(false);
let analysisController = null;

function hasAiAccess() {
  const permissions = readPermissionCache();
  return !!permissions && canAccessWorkspace('/dialysis?tab=ai', permissions.menuPaths, permissions.roleCodes);
}

function canStartAi() {
  return !disposed && activeMenu.value === 'ai' && !!currentPatientId.value && !!currentTimeValue.value
    && !aiLoading.value && !aiSaving.value && !showAiHistory.value && hasAiAccess();
}

const pageTitle = computed(() => {
  if (activeMenu.value === 'data') return 'Dialysis records';
  if (activeMenu.value === 'analysis') return 'Dialysis trend analysis';
  return 'AI-assisted analysis';
});

const pageSubtitle = computed(() => {
  if (activeMenu.value === 'data') return 'Record each dialysis session and its clinical quality indicators.';
  if (activeMenu.value === 'analysis') return 'Review historical trends to support clinical decisions.';
  return 'Generate a review-required draft from the selected dialysis data.';
});

function getDefaultTimeValue() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  return `${y}-${m}`;
}

const form = reactive({
  id: null, patientId: currentPatientId.value, recordDate: null, intervalDays: null, lastOffWeight: null, onWeight: null,
  offWeight: null, systolicBp: null, diastolicBp: null, sessionMinutes: null, ktv: null, urr: null,
  accessIssue: '', isIncomplete: false, remark: ''
});

const formPreview = computed(() => {
  if (form.isIncomplete) {
    return {
      level: 'muted',
      statusText: 'Incomplete',
      weightGain: '-',
      ufAmount: '-',
      dailyGain: '-',
      thresholdText: '-',
      hint: 'Incomplete records retain the date, interval, and notes but are excluded from weight statistics.'
    };
  }

  const lastOff = numberOrNull(form.lastOffWeight);
  const on = numberOrNull(form.onWeight);
  const off = numberOrNull(form.offWeight);
  // 自动间隔由服务端根据上一条记录推算，预览不假定固定天数。
  const interval = numberOrNull(form.intervalDays);
  const dry = resolveFormDryWeight();
  const gain = lastOff != null && on != null ? round2(on - lastOff) : null;
  const uf = on != null && off != null ? round2(on - off) : null;
  const daily = gain != null && interval > 0 ? round2(gain / interval) : null;
  const t3 = dry != null ? round2(dry * 0.03) : null;
  const t5 = dry != null ? round2(dry * 0.05) : null;

  let level = 'normal';
  let statusText = 'Awaiting data';
  let hint = 'Enter the current and previous weights to preview the session status.';
  if (gain != null && uf != null) {
    const diff = round2(uf - gain);
    if (diff > 0.3) {
      level = 'danger';
      statusText = 'Excessive ultrafiltration';
      hint = `Ultrafiltration exceeds weight gain by ${formatSignedKg(diff)}. Confirm that the target post-dialysis weight is appropriate.`;
    } else if (diff < -0.3) {
      level = 'warning';
      statusText = 'Insufficient ultrafiltration';
      hint = `Ultrafiltration is ${formatSignedKg(Math.abs(diff))} below weight gain. Review post-dialysis weight and fluid management.`;
    } else {
      level = 'ok';
      statusText = 'Ultrafiltration on target';
      hint = 'Ultrafiltration and interdialytic weight gain are broadly aligned.';
    }
  }
  if (gain != null && t5 != null && gain > t5) {
    level = 'danger';
    hint = `Weight gain exceeds the 5% dry weight threshold of ${formatKgText(t5)}. Review this carefully. `;
  }

  return {
    level,
    statusText,
    weightGain: formatKgText(gain),
    ufAmount: formatKgText(uf),
    dailyGain: daily == null ? '-' : `${daily.toFixed(2)} kg/day`,
    thresholdText: t3 != null && t5 != null ? `${t3.toFixed(2)} / ${t5.toFixed(2)} kg` : 'No dry weight reference',
    hint
  };
});

const rules = {
  recordDate: [{ required: true, message: 'Select a date', trigger: 'change' }],
  onWeight: [{
    validator: (_rule, value, callback) => {
      if (form.isIncomplete) return callback();
      if (value == null || value === '') return callback(new Error('Enter Pre-dialysis Weight'));
      return callback();
    },
    trigger: 'blur'
  }],
  offWeight: [{
    validator: (_rule, value, callback) => {
      if (form.isIncomplete) return callback();
      if (value == null || value === '') return callback(new Error('Enter Post-dialysis Weight'));
      return callback();
    },
    trigger: 'blur'
  }],
  intervalDays: [{
    validator: (_rule, value, callback) => {
      if (value == null || value === '') return callback();
      if (Number(value) < 1) return callback(new Error('The interval must be at least 1 day'));
      return callback();
    },
    trigger: 'blur'
  }]
};

const statsHero = ref(null);
const statGroups = ref([]);
const monthlyStats = ref([]);
const insightTags = ref([]);
const listFilterOverride = ref('');

const hasChartData = computed(() => chartDates.value.length > 0);

const listScopeLabel = computed(() => listFilterOverride.value === 'Allhistory' ? 'All history' : listFilterOverride.value || timeRangeLabel.value);

const tableMaxHeight = computed(() => (isMobile.value ? undefined : 520));

function rowKey(row, index) {
  return row?.id ?? row?.recordDate ?? row?.yearMonth ?? `row-${index}`;
}

const timeRangeLabel = computed(() => {
  const t = currentTimeType.value;
  const v = currentTimeValue.value;
  if (t === 'year') return `${v} yearly overview`;
  if (t === 'week') return `Week of ${v}`;
  return `${v} Monthly overview`;
});

const matchRateLevel = computed(() => {
  const r = statsHero.value?.matchRate;
  if (r == null) return '';
  if (r >= 80) return 'ring-good';
  if (r >= 60) return 'ring-mid';
  return 'ring-low';
});

// charttabledata
const chartDates = ref([]);
const chartOnWeight = ref([]);
const chartOffWeight = ref([]);
const chartDryWeight = ref([]);
const chartWeightGain = ref([]);
const chartUfAmount = ref([]);
const chartSystolic = ref([]);
const chartDiastolic = ref([]);
// 只统计同一次记录中两项血压都已填写的样本，不把单项读数折算成完整样本。
const pairedPressureCount = computed(() => chartDates.value.filter((_, index) =>
  chartSystolic.value[index] != null && chartDiastolic.value[index] != null
).length);
const chart3pct = ref([]);
const chart5pct = ref([]);
const chartDailyGain = ref([]);
const pieData = ref([]);

const commonChartConfig = computed(() => ({
  tooltip: { trigger: 'axis', confine: true },
  legend: { bottom: 0, type: isMobile.value ? 'scroll' : 'plain' },
  grid: { left: '3%', right: '4%', bottom: isMobile.value ? '22%' : '15%', containLabel: true },
  toolbox: isMobile.value ? undefined : { feature: { saveAsImage: {} } }
}));

const weightOverviewChartOption = computed(() => ({
  ...commonChartConfig.value,
  xAxis: { type: 'category', data: chartDates.value, axisLabel: { rotate: isMobile.value ? 45 : 30, fontSize: 10 } },
  yAxis: [
    { type: 'value', name: 'Weight kg', scale: true },
    { type: 'value', name: 'weight gain kg', min: 0 }
  ],
  series: [
    { name: 'Pre-dialysis Weight', type: 'line', data: chartOnWeight.value, smooth: true, itemStyle: { color: '#6366f1' } },
    { name: 'Post-dialysis Weight', type: 'line', data: chartOffWeight.value, smooth: true, itemStyle: { color: '#10b981' } },
    { name: 'Dry Weight', type: 'line', data: chartDryWeight.value, lineStyle: { type: 'dashed', color: '#64748b' }, symbol: 'none' },
    { name: 'weight gain', type: 'bar', yAxisIndex: 1, data: chartWeightGain.value, barMaxWidth: 18, itemStyle: { color: '#38bdf8', borderRadius: [4, 4, 0, 0] } },
    { name: '3% threshold', type: 'line', yAxisIndex: 1, data: chart3pct.value, lineStyle: { type: 'dashed', color: '#f59e0b' }, symbol: 'none' },
    { name: '5% threshold', type: 'line', yAxisIndex: 1, data: chart5pct.value, lineStyle: { type: 'dashed', color: '#ef4444' }, symbol: 'none' }
  ]
}));

const onWeightChartOption = computed(() => ({
  ...commonChartConfig.value,
  title: { show: false },
  xAxis: { type: 'category', data: chartDates.value, axisLabel: { rotate: isMobile.value ? 45 : 30, fontSize: 10 } },
  yAxis: { type: 'value', scale: true },
  series: [
    { name: 'Pre-dialysis Weight', type: 'line', data: chartOnWeight.value, smooth: true, itemStyle: { color: '#6366f1' } },
    { name: 'Dry weight reference', type: 'line', data: chartDryWeight.value, lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' }
  ]
}));

const offWeightChartOption = computed(() => ({
  ...commonChartConfig.value,
  title: { show: false },
  xAxis: { type: 'category', data: chartDates.value, axisLabel: { rotate: isMobile.value ? 45 : 30, fontSize: 10 } },
  yAxis: { type: 'value', scale: true },
  series: [
    { name: 'Post-dialysis Weight', type: 'line', data: chartOffWeight.value, smooth: true, itemStyle: { color: '#10b981' } },
    { name: 'Dry weight reference', type: 'line', data: chartDryWeight.value, lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' }
  ]
}));

const ufChartOption = computed(() => ({
  ...commonChartConfig.value,
  title: { show: false },
  xAxis: { type: 'category', data: chartDates.value, axisLabel: { rotate: isMobile.value ? 45 : 30, fontSize: 10 } },
  yAxis: { type: 'value' },
  series: [
    { name: 'interdialytic weight gain', type: 'line', data: chartWeightGain.value, smooth: true, itemStyle: { color: '#3b82f6' } },
    { name: 'ultrafiltration volume', type: 'line', data: chartUfAmount.value, smooth: true, itemStyle: { color: '#10b981' } },
    { name: '3% threshold', type: 'line', data: chart3pct.value, lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' },
    { name: '5% threshold', type: 'line', data: chart5pct.value, lineStyle: { type: 'dashed', color: '#F56C6C' }, symbol: 'none' }
  ]
}));

const dailyGainChartOption = computed(() => ({
  ...commonChartConfig.value,
  title: { show: false },
  xAxis: { type: 'category', data: chartDates.value, axisLabel: { rotate: isMobile.value ? 45 : 30, fontSize: 10 } },
  yAxis: { type: 'value', name: 'kg/day' },
  series: [
    { name: 'Average daily weight gain', type: 'line', data: chartDailyGain.value, smooth: true, areaStyle: { opacity: 0.12 }, itemStyle: { color: '#8b5cf6' } }
  ]
}));

const bpChartOption = computed(() => ({
  ...commonChartConfig.value,
  title: { show: false },
  xAxis: { type: 'category', data: chartDates.value, axisLabel: { rotate: isMobile.value ? 45 : 30, fontSize: 10 } },
  yAxis: { type: 'value', min: 40 },
  series: [
    { name: 'systolic', type: 'line', data: chartSystolic.value, smooth: true, itemStyle: { color: '#ef4444' } },
    { name: 'diastolic', type: 'line', data: chartDiastolic.value, smooth: true, itemStyle: { color: '#3b82f6' } },
    { name: 'Target systolic pressure', type: 'line', data: chartDates.value.map(() => 130), lineStyle: { type: 'dashed', color: '#67C23A' }, symbol: 'none' },
    { name: 'Target diastolic pressure', type: 'line', data: chartDates.value.map(() => 80), lineStyle: { type: 'dashed', color: '#67C23A' }, symbol: 'none' }
  ]
}));

const dehydrationPieOption = computed(() => ({
  title: { show: false },
  tooltip: { trigger: 'item' },
  legend: { bottom: 0, type: isMobile.value ? 'scroll' : 'plain' },
  series: [{
    type: 'pie', radius: ['40%', '70%'], avoidLabelOverlap: false,
    itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
    label: { show: true, formatter: '{b}: {c} ({d}%)' },
    data: pieData.value
  }]
}));

const monthlyChartOption = computed(() => {
  const months = monthlyStats.value.map(m => m.month);
  const avgGain = monthlyStats.value.map(m => m.avg_weight_gain == null ? null : Number(m.avg_weight_gain).toFixed(2));
  const avgUf = monthlyStats.value.map(m => m.avg_uf_amount == null ? null : Number(m.avg_uf_amount).toFixed(2));
  return {
    ...commonChartConfig.value,
    title: { show: false },
    xAxis: { type: 'category', data: months },
    yAxis: { type: 'value' },
    series: [
      { name: 'Average interdialytic weight gain', type: 'bar', data: avgGain, itemStyle: { color: '#409EFF' } },
      { name: 'Average ultrafiltration volume', type: 'bar', data: avgUf, itemStyle: { color: '#67C23A' } }
    ]
  };
});

/** Dry Weight 3%/5% threshold (excellentfirstuseafter endfield, Nothenby Dry Weightestimate)  */
function dryWeightThresholds(row) {
  const dry = row.dryWeight != null ? Number(row.dryWeight) : null;
  const t3 =
    row.weight3pct != null ? Number(row.weight3pct) : dry != null ? dry * 0.03 : null;
  const t5 =
    row.weight5pct != null ? Number(row.weight5pct) : dry != null ? dry * 0.05 : null;
  return { t3, t5 };
}

/** twodialysis sessionsbetweenweight gain: 3%～5% ideal, exceed 5% bright red */
function weightGainClass(row) {
  const gain = row.weightGain;
  if (gain == null || gain === '') return '';
  const g = Number(gain);
  if (Number.isNaN(g)) return '';
  const { t3, t5 } = dryWeightThresholds(row);
  if (t5 != null && g > t5) return 'gain-danger';
  if (t3 != null && t5 != null && g >= t3 && g <= t5) return 'gain-ideal';
  return '';
}

/** Average daily weight gain and interdialytic weight gainsamerule (totalamountover 5% thenDaily averageoneandhighlight in red)  */
function dailyWeightGainClass(row) {
  return weightGainClass(row);
}

const BP_TARGET = { sysMin: 120, sysMax: 140, diaMin: 70, diaMax: 90 };

function bpSysInRange(v) {
  const s = Number(v);
  return !Number.isNaN(s) && s >= BP_TARGET.sysMin && s <= BP_TARGET.sysMax;
}

function bpDiaInRange(v) {
  const d = Number(v);
  return !Number.isNaN(d) && d >= BP_TARGET.diaMin && d <= BP_TARGET.diaMax;
}

/** systolicsingleindependentby  120–140 highlight */
function bpSysClass(v) {
  if (v == null || v === '') return 'bp-part-na';
  return bpSysInRange(v) ? 'bp-part-ok' : 'bp-part-alert';
}

/** diastolicsingleindependentby  70–90 highlight */
function bpDiaClass(v) {
  if (v == null || v === '') return 'bp-part-na';
  return bpDiaInRange(v) ? 'bp-part-ok' : 'bp-part-alert';
}

/** Trend Analysis: averagevalueYesNofallin  120–140 / 70–90 */
function bpAvgLevel(value, isSystolic) {
  if (value == null) return 'normal';
  const n = Number(value);
  if (Number.isNaN(n)) return 'normal';
  return isSystolic
    ? n >= BP_TARGET.sysMin && n <= BP_TARGET.sysMax
      ? 'ok'
      : 'danger'
    : n >= BP_TARGET.diaMin && n <= BP_TARGET.diaMax
      ? 'ok'
      : 'danger';
}

/** wholegridbackground: doubleon targetgreenbottom, doubleAbnormalredbottom, oneon targetoneAbnormalfor inpropertybottom */
function bpChipClass(sys, dia) {
  const sysOk = bpSysInRange(sys);
  const diaOk = bpDiaInRange(dia);
  if (sys == null || sys === '' || dia == null || dia === '') return '';
  if (Number.isNaN(Number(sys)) || Number.isNaN(Number(dia))) return '';
  if (sysOk && diaOk) return 'bp-chip--all-ok';
  if (!sysOk && !diaOk) return 'bp-chip--all-alert';
  return 'bp-chip--partial';
}

function dehydrationTagType(status) {
  if (status === 'TOO_MUCH') return 'danger';
  if (status === 'INSUFFICIENT') return 'warning';
  return 'success';
}

function dehydrationLabel(status) {
  if (status === 'TOO_MUCH') return 'Excessive ultrafiltration';
  if (status === 'INSUFFICIENT') return 'Insufficient ultrafiltration';
  if (status === 'MATCH') return 'match';
  return '-';
}

function buildStatDisplay(s) {
  const fmt = (v) => (v != null && v !== '' ? Number(v).toFixed(2) : '—');
  const total = s.totalCount || 0;

  if (total === 0) {
    statsHero.value = null;
    statGroups.value = [];
    return;
  }

  const over5 = s.over5pctCount;
  const idealGain = s.idealGainCount;
  const under3 = s.under3pctCount;
  const bpAbn = s.bpAbnormalCount;
  const bpSysAbn = s.bpSysAbnormalCount;
  const bpDiaAbn = s.bpDiaAbnormalCount;
  const avgSys = s.avgSystolicBp;
  const avgDia = s.avgDiastolicBp;

  statsHero.value = {
    totalCount: total,
    matchRate: s.dehydrationMatchRate,
    matchCount: s.matchCount || 0,
    avgGain: fmt(s.avgWeightGain),
    avgUf: fmt(s.avgUfAmount),
    tooMuch: s.tooMuchCount || 0,
    insufficient: s.insufficientCount || 0
  };

  statGroups.value = [
    {
      title: 'Weight and fluid removal',
      icon: 'ScaleToOriginal',
      items: [
        { label: 'Average interdialytic weight gain', value: fmt(s.avgWeightGain), unit: 'kg' },
        { label: 'Average ultrafiltration volume', value: fmt(s.avgUfAmount), unit: 'kg' },
        { label: 'Average daily weight gain', value: fmt(s.avgDailyWeightGain), unit: 'kg/day' },
        { label: 'Peak weight gain', value: fmt(s.maxWeightGain), unit: 'kg' },
        { label: 'Average interval', value: fmt(s.avgIntervalDays), unit: 'days' }
      ]
    },
    {
      title: 'Blood pressure monitoring',
      icon: 'Monitor',
      items: [
        {
          label: 'Average systolic pressure',
          value: fmt(s.avgSystolicBp),
          unit: 'mmHg',
          hint: 'target 120–140',
          level: bpAvgLevel(avgSys, true)
        },
        {
          label: 'Average diastolic pressure',
          value: fmt(s.avgDiastolicBp),
          unit: 'mmHg',
          hint: 'target 70–90',
          level: bpAvgLevel(avgDia, false)
        },
        {
          label: 'Abnormal systolic readings',
          value: bpSysAbn ?? '—',
          unit: 'times',
          hint: 'Outside 120–140',
          level: bpSysAbn == null ? 'normal' : bpSysAbn > 0 ? 'danger' : 'ok'
        },
        {
          label: 'Abnormal diastolic readings',
          value: bpDiaAbn ?? '—',
          unit: 'times',
          hint: 'Outside 70–90',
          level: bpDiaAbn == null ? 'normal' : bpDiaAbn > 0 ? 'warn' : 'ok'
        },
        {
          label: 'Total abnormal blood pressure readings',
          value: bpAbn ?? '—',
          unit: 'times',
          hint: 'Either systolic or diastolic pressure outside the target range',
          level: bpAbn == null ? 'normal' : bpAbn > 0 ? 'warn' : 'ok'
        }
      ]
    },
    {
      title: 'Risk alerts',
      icon: 'Warning',
      items: [
        { label: 'Weight gain above target(>5%)', value: over5 ?? '—', unit: 'times', level: over5 == null ? 'normal' : over5 > 0 ? 'danger' : 'ok' },
        { label: 'Weight gain within target(3%-5%)', value: idealGain ?? '—', unit: 'times', level: idealGain > 0 ? 'ok' : 'normal' },
        { label: 'Weight gain below target(<3%)', value: under3 ?? '—', unit: 'times', level: under3 == null ? 'normal' : under3 > 0 ? 'warn' : 'ok' },
        {
          label: 'Ultrafiltration on target',
          value: s.dehydrationMatchRate == null ? '—' : s.matchCount,
          unit: 'times',
          hint: 'Ultrafiltration and weight gain differ by no more than 0.3 kg',
          level: (s.matchCount || 0) > 0 ? 'ok' : 'normal'
        },
        { label: 'Excessive ultrafiltration', value: s.dehydrationMatchRate == null ? '—' : s.tooMuchCount, unit: 'times', level: s.dehydrationMatchRate == null ? 'normal' : s.tooMuchCount > 0 ? 'danger' : 'ok' },
        { label: 'Insufficient ultrafiltration', value: s.dehydrationMatchRate == null ? '—' : s.insufficientCount, unit: 'times', level: s.dehydrationMatchRate == null ? 'normal' : s.insufficientCount > 0 ? 'warn' : 'ok' }
      ]
    }
  ];
}

function goToDataEntry() {
  invalidateView();
  activeMenu.value = 'data';
  return loadData();
}

function buildInsightTags(s) {
  const tags = [];
  const rate = s.dehydrationMatchRate;
  if (rate >= 80) tags.push({ text: `Ultrafiltration target rate ${rate}% · Good`, type: 'success' });
  else if (rate >= 60) tags.push({ text: `Ultrafiltration target rate ${rate}% · Fair`, type: 'warning' });
  else if (rate != null) tags.push({ text: `Ultrafiltration target rate ${rate}% · Needs improvement`, type: 'danger' });

  if ((s.over5pctCount || 0) > 0) {
    tags.push({ text: `${s.over5pctCount} sessions with weight gain above 5% of dry weight`, type: 'danger' });
  }
  if ((s.idealGainCount || 0) > 0) {
    tags.push({ text: `${s.idealGainCount} sessions with weight gain within the 3%–5% target range`, type: 'success' });
  }

  if ((s.bpSysAbnormalCount || 0) > 0) {
    tags.push({ text: `${s.bpSysAbnormalCount} abnormal systolic readings (target 120–140) `, type: 'warning' });
  }
  if ((s.bpDiaAbnormalCount || 0) > 0) {
    tags.push({ text: `${s.bpDiaAbnormalCount} abnormal diastolic readings (target 70–90) `, type: 'warning' });
  }

  if ((s.tooMuchCount || 0) > (s.insufficientCount || 0)) {
    tags.push({ text: 'Excessive ultrafiltration occurred more often in this period', type: 'info' });
  } else if ((s.insufficientCount || 0) > (s.tooMuchCount || 0)) {
    tags.push({ text: 'Insufficient ultrafiltration occurred more often in this period', type: 'info' });
  }

  insightTags.value = tags;
}

function formatDateWithWeek(dateStr) {
  if (!dateStr) return '-';
  return `${formatDateMain(dateStr)} (${formatDateWeek(dateStr)})`;
}

function formatDateMain(dateStr) {
  if (!dateStr) return '-';
  return String(dateStr).slice(0, 10);
}

function formatDateWeek(dateStr) {
  if (!dateStr) return '-';
  const weekDays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
  const d = new Date(dateStr);
  if (isNaN(d.getTime())) return '-';
  return weekDays[d.getDay()];
}

function formatDateTime(val) {
  if (!val) return '-';
  return String(val).replace('T', ' ').slice(0, 16);
}

function formatNum(val) {
  if (val == null || val === '') return '-';
  const n = Number(val);
  return Number.isNaN(n) ? val : n.toFixed(2);
}

function numberOrNull(val) {
  if (val == null || val === '') return null;
  const n = Number(val);
  return Number.isNaN(n) ? null : n;
}

function round2(val) {
  return Math.round(Number(val) * 100) / 100;
}

function formatKgText(val) {
  if (val == null || val === '') return '-';
  const n = Number(val);
  return Number.isNaN(n) ? '-' : `${n.toFixed(2)} kg`;
}

function formatSignedKg(val) {
  const n = Number(val);
  if (Number.isNaN(n)) return '-';
  return `${n.toFixed(2)} kg`;
}

function resolveFormDryWeight() {
  if (!form.recordDate) return null;
  const month = String(form.recordDate).slice(0, 7);
  const patientId = form.patientId || currentPatientId.value;
  const matched = records.value.find(r =>
    r.patientId === patientId &&
    r.recordDate &&
    String(r.recordDate).slice(0, 7) === month &&
    r.dryWeight != null
  );
  return matched ? Number(matched.dryWeight) : null;
}

function cardStatusClass(status) {
  if (status === 'TOO_MUCH') return 'card-status-danger';
  if (status === 'INSUFFICIENT') return 'card-status-warn';
  if (status === 'MATCH') return 'card-status-ok';
  return '';
}

// Patient, view and operation identities keep delayed work tied to its origin.
let disposed = false, patientEpoch = 0, viewEpoch = 0, editorEpoch = 0;
let activeFormSave = null, activeAnalysisSave = null, analysisContext = null, editingPatientId = null;
const requestVersions = new Map();
const rowOperations = new Set();
function captureContext() {
  return { epoch: viewEpoch, patientId: currentPatientId.value, timeType: currentTimeType.value, timeValue: currentTimeValue.value };
}
function isContextCurrent(context) {
  return !disposed && context.epoch === viewEpoch && context.patientId === currentPatientId.value
    && context.timeType === currentTimeType.value && context.timeValue === currentTimeValue.value;
}
function beginRequest(key) {
  const version = (requestVersions.get(key) || 0) + 1;
  requestVersions.set(key, version);
  return { ...captureContext(), key, version };
}
function isRequestCurrent(request) {
  return isContextCurrent(request) && requestVersions.get(request.key) === request.version;
}
function clearStats() {
  statsHero.value = null; statGroups.value = []; monthlyStats.value = []; insightTags.value = []; pieData.value = [];
  for (const values of [chartDates, chartOnWeight, chartOffWeight, chartDryWeight, chartWeightGain, chartUfAmount,
    chartSystolic, chartDiastolic, chart3pct, chart5pct, chartDailyGain]) values.value = [];
}
function invalidateView() {
  viewEpoch++;
  records.value = []; listFilterOverride.value = ''; clearStats();
  analysisController?.abort();
  analysisController = null;
  historyLoading.value = false; historyUnavailable.value = false;
  aiResult.value = ''; currentAiResult.value = null; analysisContext = null; aiHistory.value = []; showAiHistory.value = false;
  loading.value = false; chartLoading.value = false; aiLoading.value = false;
  activeAnalysisSave = null; aiSaving.value = false;
}
function invalidateEditor() {
  editorEpoch++; activeFormSave = null; formSaving.value = false;
}
function clearForm() {
  Object.assign(form, {
    id: null, patientId: currentPatientId.value, recordDate: null, intervalDays: null, lastOffWeight: null, onWeight: null,
    offWeight: null, systolicBp: null, diastolicBp: null, sessionMinutes: null, ktv: null, urr: null,
    accessIssue: '', isIncomplete: false, remark: ''
  });
  editingPatientId = null;
}

async function loadData() {
  const request = beginRequest('records');
  if (!request.patientId || disposed) { records.value = []; loading.value = false; return; }
  listFilterOverride.value = '';
  loading.value = true;
  try {
    const res = await listRecords(request.timeType, request.timeValue, request.patientId);
    if (!isRequestCurrent(request)) return;
    if (res.code === 200) {
      records.value = Array.isArray(res.data) ? res.data : [];
    } else {
      records.value = [];
      ElMessage.error(res.msg || 'Failed to load records');
    }
  } catch {
    if (!isRequestCurrent(request)) return;
    records.value = [];
    ElMessage.error('Failed to load records. Check the network or server connection.');
  } finally {
    if (isRequestCurrent(request)) loading.value = false;
  }
}

async function loadAllRecords() {
  const request = beginRequest('records');
  if (!request.patientId || disposed) { records.value = []; loading.value = false; return; }
  listFilterOverride.value = 'Allhistory';
  loading.value = true;
  try {
    const res = await listRecords(null, '', request.patientId);
    if (!isRequestCurrent(request)) return;
    if (res.code === 200) {
      records.value = Array.isArray(res.data) ? res.data : [];
      if (records.value.length) {
        ElMessage.success(`Loaded all ${records.value.length} records`);
      } else {
        ElMessage.info('No dialysis records in the database');
      }
    } else {
      records.value = [];
      ElMessage.error(res.msg || 'Failed to load');
    }
  } catch {
    if (!isRequestCurrent(request)) return;
    records.value = [];
    ElMessage.error('Failed to load');
  } finally {
    if (isRequestCurrent(request)) loading.value = false;
  }
}

function refreshRecords() {
  return listFilterOverride.value === 'Allhistory' ? loadAllRecords() : loadData();
}

function switchToYearFilter() {
  listFilterOverride.value = '';
  const y = new Date().getFullYear();
  currentTimeType.value = 'year';
  currentTimeValue.value = String(y);
  onTimeChange();
}

async function loadPatientList() {
  try {
    const res = await getPatientNames();
    if (disposed) return;
    if (res.code === 200) {
      patientList.value = res.data || [];
    }
  } catch (e) {
    if (disposed || e?.code === 'ERR_CANCELED') return;
    const status = Number(e?.response?.status || e?.code);
    console.error('patient_names_failed', { status: Number.isInteger(status) && status >= 400 && status <= 599 ? status : 0 });
  }
}

async function loadStats() {
  const request = beginRequest('stats');
  if (!request.patientId || disposed) { clearStats(); chartLoading.value = false; return; }
  chartLoading.value = true;
  try {
    const [statsRes, chartRes] = await Promise.all([
      getStats(request.timeType, request.timeValue, request.patientId),
      getChartData(request.timeType, request.timeValue, request.patientId)
    ]);
    if (!isRequestCurrent(request)) return;
    const chartData = chartRes.code === 200 ? chartRes.data : null;
    if (statsRes.code === 200) {
      const s = statsRes.data;
      buildStatDisplay(s);
      if (!s.totalCount) {
        insightTags.value = [];
      }
      monthlyStats.value = s.monthlyStats || [];
      pieData.value = [
        { value: s.tooMuchCount || 0, name: 'Excessive ultrafiltration', itemStyle: { color: '#ef4444' } },
        { value: s.insufficientCount || 0, name: 'Insufficient ultrafiltration', itemStyle: { color: '#f59e0b' } },
        { value: s.matchCount || 0, name: 'Ultrafiltration on target', itemStyle: { color: '#10b981' } }
      ];
      if (s.totalCount) buildInsightTags(s);
    }
    if (chartData) {
      const c = chartData;
      chartDates.value = c.dateList || [];
      chartOnWeight.value = c.onWeightList || [];
      chartOffWeight.value = c.offWeightList || [];
      chartDryWeight.value = c.dryWeightList || [];
      chartWeightGain.value = c.weightGainList || [];
      chartUfAmount.value = c.ufAmountList || [];
      chartSystolic.value = c.systolicBpList || [];
      chartDiastolic.value = c.diastolicBpList || [];
      chart3pct.value = c.weight3pctList || [];
      chart5pct.value = c.weight5pctList || [];
      chartDailyGain.value = c.dailyWeightGainList || [];
    }
  } catch {
    if (!isRequestCurrent(request)) return;
    clearStats(); ElMessage.error('Failed to load statistics');
  } finally {
    if (isRequestCurrent(request)) chartLoading.value = false;
  }
}

function handleAdd() {
  if (disposed || !currentPatientId.value) return;
  invalidateEditor(); editingPatientId = null;
  isEdit.value = false;
  dialogTitle.value = 'Add dialysis record';
  Object.assign(form, {
    id: null, patientId: currentPatientId.value, recordDate: null, intervalDays: null, lastOffWeight: null, onWeight: null,
    offWeight: null, systolicBp: null, diastolicBp: null, sessionMinutes: null, ktv: null, urr: null,
    accessIssue: '', isIncomplete: false, remark: ''
  });
  dialogVisible.value = true;
}

function handleEdit(row) {
  if (disposed || !currentPatientId.value || (row.patientId && Number(row.patientId) !== Number(currentPatientId.value))) return;
  invalidateEditor(); editingPatientId = row.patientId || currentPatientId.value;
  isEdit.value = true;
  dialogTitle.value = 'Edit dialysis record';
  Object.assign(form, {
    id: row.id, patientId: row.patientId || currentPatientId.value, recordDate: row.recordDate, intervalDays: row.intervalDays ?? null,
    lastOffWeight: row.lastOffWeight, onWeight: row.onWeight, offWeight: row.offWeight,
    systolicBp: row.systolicBp, diastolicBp: row.diastolicBp,
    sessionMinutes: row.sessionMinutes, ktv: row.ktv, urr: row.urr, accessIssue: row.accessIssue || '',
    isIncomplete: row.recordType === 'INCOMPLETE',
    remark: row.remark || ''
  });
  dialogVisible.value = true;
}

async function handleDelete(id) {
  const key = 'record:' + id;
  if (disposed || !currentPatientId.value || rowOperations.has(key)) return;
  const context = captureContext();
  rowOperations.add(key);
  try {
    const res = await deleteRecord(id);
    if (!isContextCurrent(context)) return;
    if (res.code === 200) {
      ElMessage.success('Deleted successfully');
      refreshRecords();
    } else {
      ElMessage.error(res.msg || 'Failed to delete');
    }
  } catch {
    if (isContextCurrent(context)) ElMessage.error('Failed to delete');
  } finally {
    rowOperations.delete(key);
  }
}

async function submitForm() {
  if (disposed || !dialogVisible.value || formSaving.value) return;
  if (!form.patientId || !currentPatientId.value) { ElMessage.warning('Select a patient first.'); return; }
  if (isEdit.value && Number(form.patientId) !== Number(editingPatientId)) return;
  const signature = JSON.stringify(form), payload = JSON.parse(signature), isEditing = isEdit.value;
  const operation = { epoch: patientEpoch, editor: editorEpoch, patientId: currentPatientId.value };
  activeFormSave = operation; formSaving.value = true;
  const ownsEditor = () => !disposed && activeFormSave === operation && operation.epoch === patientEpoch
    && operation.editor === editorEpoch && operation.patientId === currentPatientId.value && dialogVisible.value;
  const draftUnchanged = () => signature === JSON.stringify(form);
  try {
    const valid = await formRef.value?.validate().catch(() => false);
    if (!valid || !ownsEditor() || !draftUnchanged()) return;
    const duplicate = records.value.find(row =>
      row.id !== payload.id &&
      Number(row.patientId) === Number(payload.patientId) &&
      row.recordDate === payload.recordDate
    );
    if (duplicate) {
      ElMessage.warning(`A dialysis record already exists for ${payload.recordDate}. Edit the existing record for that date.`);
      return;
    }
    // 数字输入框清空时可能给出 undefined，统一发送 null，保留数值 0。
    for (const field of ['intervalDays', 'lastOffWeight', 'onWeight', 'offWeight', 'systolicBp', 'diastolicBp', 'sessionMinutes', 'ktv', 'urr']) {
      if (payload[field] == null || payload[field] === '') payload[field] = null;
    }
    payload.recordType = payload.isIncomplete ? 'INCOMPLETE' : 'NORMAL';
    delete payload.isIncomplete;
    const res = await (isEditing ? updateRecord : saveRecord)(payload);
    if (!ownsEditor() || !draftUnchanged()) return;
    if (res.code === 200) {
      ElMessage.success(isEditing ? 'Updated successfully' : 'Saved successfully');
      dialogVisible.value = false;
      refreshRecords();
    } else {
      ElMessage.error(res.msg || 'Operation failed');
    }
  } catch {
    if (ownsEditor() && draftUnchanged()) ElMessage.error('Operation failed');
  } finally {
    if (activeFormSave === operation) { activeFormSave = null; formSaving.value = false; }
  }
}

function onTimeTypeChange() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  if (currentTimeType.value === 'year') {
    currentTimeValue.value = String(y);
  } else if (currentTimeType.value === 'month') {
    currentTimeValue.value = `${y}-${m}`;
  } else {
    currentTimeValue.value = `${y}-${m}-01`;
  }
  onTimeChange();
}

function onTimeChange() {
  if (activeMenu.value === 'ai') return;
  loadData();
  if (activeMenu.value === 'analysis') loadStats();
}

// 生成分析会调用外部服务。进入页面、切换患者和调整时间范围时只重置视图，等待用户明确点击。
async function loadAiAnalysis() {
  if (!canStartAi()) return;
  const request = beginRequest('analysis');
  analysisController = new AbortController();
  currentAiResult.value = null; analysisContext = null; aiResult.value = '';
  aiLoading.value = true;
  try {
    const res = await analyzeDialysis(request.timeType, request.timeValue, request.patientId, analysisController.signal);
    if (!isRequestCurrent(request) || !hasAiAccess()) return;
    if (res.code !== 200 || !res.data?.rawText?.trim()) {
      ElMessage.warning('No analysis was returned.');
      return;
    }
    currentAiResult.value = res.data;
    analysisContext = request;
    aiResult.value = res.data.rawText;
  } catch {
    // 公共请求层已提示失败，取消的请求无需再次提示，也不能当作报告展示。
  } finally {
    if (isRequestCurrent(request)) {
      analysisController = null;
      aiLoading.value = false;
    }
  }
}

async function handleSaveAnalysis() {
  if (!hasAiAccess() || aiSaving.value || !currentAiResult.value || !analysisContext || !isRequestCurrent(analysisContext)) return;
  const context = analysisContext;
  if (!currentPatientId.value) {
    ElMessage.warning('Select a patient first.');
    return;
  }
  const vo = currentAiResult.value;
  const record = {
    timeType: context.timeType,
    timeValue: context.timeValue,
    periodLabel: vo.periodLabel || timeRangeLabel.value,
    analysisContent: vo.rawText,
    patientId: context.patientId,
    dwAdjustNeeded: vo.dwAdjustNeeded,
    dwAdjustAmount: vo.dwAdjustAmount,
    dwTargetWeight: vo.dwTargetWeight,
    dwAdjustReason: vo.dwAdjustReason,
    weightControlEval: vo.weightControlEval,
    dehydrationEval: vo.dehydrationEval,
    bpControlEval: vo.bpControlEval,
    mainRisk: vo.mainRisk,
    dietAdvice: vo.dietAdvice,
    fluidAdvice: vo.fluidAdvice,
    exerciseAdvice: vo.exerciseAdvice,
    medicationAdvice: vo.medicationAdvice,
    followUpAdvice: vo.followUpAdvice,
    totalCount: vo.totalCount,
    avgOnWeight: vo.avgOnWeight,
    avgOffWeight: vo.avgOffWeight,
    avgWeightGain: vo.avgWeightGain,
    avgUfAmount: vo.avgUfAmount,
    dehydrationMatchRate: vo.dehydrationMatchRate
  };
  const operation = {};
  activeAnalysisSave = operation; aiSaving.value = true;
  try {
    const res = await saveAnalysis(record);
    if (!isRequestCurrent(context) || activeAnalysisSave !== operation) return;
    if (res.code === 200) {
      ElMessage.success('Analysis saved successfully.');
      loadAiHistory();
    } else {
      ElMessage.error(res.msg || 'Failed to save');
    }
  } catch {
    // 保存失败由公共请求层提示，保留报告以便用户核对。
  } finally {
    if (activeAnalysisSave === operation) { activeAnalysisSave = null; aiSaving.value = false; }
  }
}

async function loadAiHistory() {
  if (disposed || activeMenu.value !== 'ai' || !currentPatientId.value || !hasAiAccess()) return;
  const request = beginRequest('history');
  historyLoading.value = true;
  historyUnavailable.value = false;
  aiHistory.value = [];
  try {
    const res = await listHistory(request.timeType, request.timeValue, request.patientId);
    if (!isRequestCurrent(request) || !hasAiAccess()) return;
    if (res.code !== 200 || !Array.isArray(res.data)
        || res.data.some(item => Number(item?.patientId) !== Number(request.patientId))) {
      historyUnavailable.value = true;
      return;
    }
    aiHistory.value = res.data;
  } catch {
    if (isRequestCurrent(request)) historyUnavailable.value = true;
  } finally {
    if (isRequestCurrent(request)) historyLoading.value = false;
  }
}

function toggleAiHistory() {
  if (disposed || activeMenu.value !== 'ai' || !currentPatientId.value || !hasAiAccess() || aiLoading.value || aiSaving.value) return;
  showAiHistory.value = !showAiHistory.value;
  if (showAiHistory.value) {
    loadAiHistory();
  }
}

function viewHistoryItem(item) {
  if (!hasAiAccess() || !showAiHistory.value || !aiHistory.value.includes(item) || Number(item.patientId) !== Number(currentPatientId.value)) return;
  analysisContext = null;
  aiResult.value = item.analysisContent;
  currentAiResult.value = null;
  showAiHistory.value = false;
}

async function handleDeleteAnalysis(id) {
  if (!hasAiAccess() || !showAiHistory.value || !aiHistory.value.some(item => item.id === id)) return;
  const key = 'analysis:' + id;
  if (disposed || !currentPatientId.value || rowOperations.has(key)) return;
  const context = captureContext();
  rowOperations.add(key);
  try {
    const res = await deleteAnalysis(id);
    if (!isContextCurrent(context)) return;
    if (res.code === 200) {
      ElMessage.success('Deleted successfully');
      loadAiHistory();
    } else {
      ElMessage.error(res.msg || 'Failed to delete');
    }
  } catch {
    // 公共请求层统一提示删除失败。
  } finally {
    rowOperations.delete(key);
  }
}

function formatAiResult(text) {
  if (!text) return '';
  // Source narrative remains literal; only the presentation markup below is HTML.
  text = String(text).replace(/[&<>"']/g, char => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[char]));
  const match = /【(?:Dry weight adjustment conclusion|干体重调整结论|Dry Weightadjustment conclusion)】/.exec(text);
  const marker = match?.[0] || '';
  const idx = match?.index ?? -1;
  const bodyPart = idx >= 0 ? text.slice(0, idx) : text;
  const conclusionPart = idx >= 0 ? text.slice(idx + marker.length) : '';

  let html = bodyPart
    .replace(/\n/g, '<br>')
    .replace(/^(\d+[\., ].*)$/gm, '<strong>$1</strong>');

  if (conclusionPart.trim()) {
    // filterremoveend  ```json ... ``` replacecodeblock
    const cleanConclusion = conclusionPart.replace(/```json[\s\S]*?```\s*$/, '').trim();
    const lines = cleanConclusion.split('\n').map(l => l.trim()).filter(Boolean);
    const rows = lines.map((line) => {
      const m = line.match(/^(.+?)[:：]\s*(.+)$/);
      if (!m) return `<p class="ai-dw-line">${line}</p>`;
      const key = m[1];
      const val = m[2];
      const highlight = /adjustment amount|调整幅度|调整量/i.test(key) ? ' highlight' : '';
      return `<div class="ai-dw-line"><span class="ai-dw-key">${key}</span><span class="ai-dw-val${highlight}">${val}</span></div>`;
    }).join('');
    html += `<div class="ai-dw-conclusion"><strong>${marker}</strong>${rows}</div>`;
  }

  return DOMPurify.sanitize(html, { ALLOWED_TAGS: ['br','strong','div','span','p'], ALLOWED_ATTR: ['class'] });
}

function dwAdjustmentLabel(value) {
  if (['Yes', '是'].includes(value)) return 'Adjustment recommended';
  if (['No', '否'].includes(value)) return 'No adjustment needed';
  return value == null ? '' : String(value);
}

function dwAdjustmentTagType(value) {
  if (['Yes', '是'].includes(value)) return 'warning';
  if (['No', '否'].includes(value)) return 'success';
  return 'info';
}

function evalTagType(value) {
  if (value === 'excellent') return 'success';
  if (value === 'Good') return 'primary';
  if (value === 'Fair') return 'warning';
  if (value === 'difference') return 'danger';
  return 'info';
}

async function handleExportData() {
  const request = beginRequest('export');
  if (!request.patientId || disposed) return;
  try {
    const res = await listRecords(request.timeType, request.timeValue, request.patientId);
    if (!isRequestCurrent(request)) return;
    if (res.code !== 200 || !res.data || !res.data.length) {
      ElMessage.warning('No data to export for this period');
      return;
    }
    const rows = res.data;
    const headers = ['Date', 'Previous post-dialysis weight (kg)', 'Pre-dialysis weight (kg)', 'Post-dialysis weight (kg)', 'Interval (days)', 'Interdialytic weight gain (kg)', 'Ultrafiltration (kg)', 'Systolic', 'Diastolic', 'Fluid removal status', 'Notes'];
    const statusMap = { TOO_MUCH: 'Excessive ultrafiltration', INSUFFICIENT: 'Insufficient ultrafiltration', MATCH: 'Ultrafiltration on target', '': '' };
    const csvRows = rows.map(r => [
      r.recordDate || '',
      r.lastOffWeight ?? '',
      r.onWeight ?? '',
      r.offWeight ?? '',
      r.intervalDays ?? '',
      r.weightGain ?? '',
      r.ufAmount ?? '',
      r.systolicBp ?? '',
      r.diastolicBp ?? '',
      statusMap[r.dehydrationStatus] || '',
      (r.remark || '').replace(/,/g, ', ').replace(/\n/g, ' ')
    ]);
    const csvContent = [headers, ...csvRows].map(arr => arr.join(',')).join('\n');
    const BOM = '\uFEFF';
    const blob = new Blob([BOM + csvContent], { type: 'text/csv;charset=utf-8;' });
    const link = document.createElement('a');
    const url = URL.createObjectURL(blob);
    link.href = url;
    const fileName = `Dialysis_data_${request.patientId}_${request.timeValue || 'All'}.csv`;
    link.setAttribute('download', fileName);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
    ElMessage.success(`Exported ${rows.length} records`);
  } catch (e) {
    if (!isRequestCurrent(request)) return;
    ElMessage.error('Export failed: ' + (e.message || 'Unknown error'));
  }
}

async function downloadAllCharts() {
  const el = document.querySelector('.dialysis-manager .charts-block');
  if (!el) {
    ElMessage.warning('Chart area not found');
    return;
  }
  try {
    ElMessage.info('Generating image. Please wait...');
    const canvas = await html2canvas(el, {
      backgroundColor: '#ffffff',
      scale: 2,
      useCORS: true,
      allowTaint: true,
      logging: false
    });
    const link = document.createElement('a');
    link.download = `Dialysis_trend_charts_${currentTimeValue.value || 'All'}.png`;
    link.href = canvas.toDataURL('image/png');
    link.click();
    ElMessage.success('Charts downloaded');
  } catch (e) {
    ElMessage.error('Download failed: ' + (e.message || 'Unknown error'));
  }
}

function syncActiveMenuFromRoute() {
  const tab = route.query.tab;
  if (tab === 'analysis' || tab === 'ai') {
    activeMenu.value = tab;
  } else {
    activeMenu.value = 'data';
  }
}

function loadActiveView() {
  if (disposed || !currentPatientId.value) return;
  if (activeMenu.value === 'analysis') loadStats();
  else if (activeMenu.value === 'data') loadData();
}
watch(() => route.query.tab, () => {
  invalidateView();
  dialogVisible.value = false;
  syncActiveMenuFromRoute();
  loadActiveView();
}, { flush: 'sync' });

watch(currentPatientId, () => {
  patientEpoch++; invalidateView(); invalidateEditor();
  dialogVisible.value = false; clearForm(); isEdit.value = false;
  loadActiveView();
}, { flush: 'sync' });
watch([currentTimeType, currentTimeValue], invalidateView, { flush: 'sync' });
watch(dialogVisible, visible => { if (!visible) invalidateEditor(); }, { flush: 'sync' });

function checkMobile() {
  isMobile.value = window.innerWidth <= 768;
}

// listen"dataincomplete"selectselectStatus, Automaticclear/restoreWeightfield validateNotice
watch(() => form.isIncomplete, (val) => {
  if (val) {
    formRef.value?.clearValidate(['onWeight', 'offWeight']);
  }
});

onMounted(() => {
  currentTimeValue.value = getDefaultTimeValue();
  checkMobile();
  window.addEventListener('resize', checkMobile);
  syncActiveMenuFromRoute();
  loadPatientList();
  loadActiveView();
});

onUnmounted(() => {
  disposed = true; patientEpoch++; invalidateView(); invalidateEditor();
  window.removeEventListener('resize', checkMobile);
});
</script>

<style scoped src="./dialysis-manager.css"></style>

<style scoped>
.chart-coverage {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 14px;
  margin: 0 0 14px;
  color: var(--ink-500);
  font-size: 14px;
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
}
.chart-coverage strong { color: var(--care-800); }
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.toolbar { align-items: center; gap: 10px; }
.toolbar :deep(.el-button) { min-height: 44px; margin: 0; }
@media (max-width: 640px) { .record-highlight { flex-wrap: wrap; } .record-actions { display: flex; flex-wrap: wrap; gap: 10px; } .record-actions :deep(.el-button) { flex: 1; margin: 0; min-height: 44px; } }
</style>
