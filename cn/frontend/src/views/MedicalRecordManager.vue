<template>
  <el-container class="module-page medical-record-manager">
    <section v-if="focusedMode" class="focused-source">
      <WorkspacePageHeader :title="correctionCopy.linkedTitle" eyebrow="来源记录" />
      <h2>{{ knownPatientName(currentPatientId) || correctionCopy.patientProfile }}</h2>
      <p v-if="currentPatientId != null">{{ correctionCopy.patientId }} {{ currentPatientId }}</p>
      <template v-if="focusedPatientConflict"><p role="alert">{{ correctionCopy.patientConflict }}</p><button type="button" @click="recoverCurrentPatient">{{ correctionCopy.recoverPatient }}</button></template>
      <template v-else><p v-if="sourceFocus.state.loading" role="status">{{ correctionCopy.checkingSource }}</p><p v-if="sourceFocus.state.error" role="alert">{{ correctionCopy.sourceUnavailable }}</p><button type="button" :disabled="sourceFocus.state.loading" @click="sourceFocus.reload">{{ correctionCopy.recheckSource }}</button><button v-if="sourceFocus.state.record" type="button" @click="currentRecord=sourceFocus.state.record;detailDialogVisible=true">{{ correctionCopy.openDetails }}</button></template>
    </section>
    <el-main v-if="!focusedMode" class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :title="pageTitle" :description="pageSubtitle" eyebrow="健康照护 · 记录与管理">
          <p class="record-patient-context">档案编号 <strong>{{ displayedPatientId || '请先选择患者' }}</strong></p>
          <template #actions>
            <img
              class="record-heading-art"
              :src="recordsCareSmall"
              :srcset="`${recordsCareSmall} 320w, ${recordsCare} 640w`"
              sizes="(max-width: 375px) 80px, (max-width: 768px) 96px, 160px"
              width="320"
              height="213"
              alt=""
              decoding="async"
            />
          </template>
        </WorkspacePageHeader>

        <div class="content-panel">
        <!-- Upload and Recognize -->
        <div v-show="activeMenu === 'upload'" class="upload-panel">
          <p class="submission-patient">录入患者：{{ patientIdentity(uploadForm.patientId, uploadForm.patientName) }}</p>
          <el-form :disabled="uploadSaving" :model="uploadForm" label-width="100px" class="upload-form">
            <el-form-item label="患者" required>
              <PatientSelect v-model="uploadForm.patientId" placeholder="选择患者" filterable style="max-width: 320px" :patients="patientList" />
            </el-form-item>
            <el-form-item label="报告类型">
              <el-select v-model="uploadForm.recordType" placeholder="请选择" style="max-width: 320px">
                <el-option label="血液检查" value="BLOOD" />
                <el-option label="尿液检查" value="URINE" />
                <el-option label="肝功能" value="LIVER" />
                <el-option label="肾功能" value="KIDNEY" />
                <el-option label="骨代谢" value="BONE" />
                <el-option label="铁代谢" value="IRON" />
                <el-option label="影像报告" value="IMAGE" />
                <el-option label="其他" value="OTHER" />
              </el-select>
            </el-form-item>
            <el-form-item label="处理方式">
              <el-radio-group v-model="uploadMode">
                <el-radio-button value="recognize">上传并识别</el-radio-button>
                <el-radio-button value="archive">仅归档</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="报告文件" required>
              <el-upload
                ref="uploadRef"
                drag
                action="#"
                :auto-upload="false"
                :limit="10"
                multiple
                accept="image/*,.pdf"
                :file-list="uploadFiles"
                :on-remove="handleFileRemove"
                :disabled="uploadSaving"
                :on-change="handleFileChange"
                class="upload-drop"
              >
                <el-icon :size="40"><UploadFilled /></el-icon>
                <div class="upload-text">将报告拖到此处、<em>点击上传</em>或粘贴图片，支持多文件。</div>
                <template #tip>
                  <div class="el-upload__tip">支持 JPG、PNG 和 PDF；PDF 最多处理前 30 页，手机照片会在上传前压缩。</div>
                </template>
              </el-upload>
              <p v-if="filesProcessing" role="status" aria-live="polite">正在准备照片，请稍候…</p>
              <div v-if="isMobile" class="mobile-upload-actions">
                <el-button type="primary" plain size="small" @click="triggerCameraUpload('page')">
                  <el-icon><Camera /></el-icon> 拍照
                </el-button>
                <el-button type="info" plain size="small" @click="triggerAlbumUpload('page')">
                  <el-icon><Picture /></el-icon> 从相册选择
                </el-button>
              </div>
            </el-form-item>

            <!-- onlyarchivemode: recordinformationtablesingle -->
            <template v-if="uploadMode === 'archive'">
              <el-form-item label="报告日期">
                <el-date-picker v-model="archiveForm.recordDate" type="date" value-format="YYYY-MM-DD" style="max-width: 320px" />
              </el-form-item>
              <el-form-item label="医院">
                <el-input v-model="archiveForm.hospitalName" style="max-width: 400px" />
              </el-form-item>
              <el-form-item label="医生">
                <el-input v-model="archiveForm.doctorName" style="max-width: 320px" />
              </el-form-item>
              <el-form-item label="备注">
                <el-input v-model="archiveForm.remark" type="textarea" :rows="2" style="max-width: 400px" />
              </el-form-item>

              <!-- onlyarchivemode: ManualfillwriteExaminationitem -->
              <el-form-item label-width="0">
                <el-divider content-position="left">检验项目明细（可选）</el-divider>
                <div class="recognize-items-toolbar">
                  <span class="recognize-items-count">共 {{ archiveItems.length }} 项</span>
                  <div class="recognize-items-actions">
                    <el-button size="small" type="primary" plain @click="addArchiveItem">新增一行</el-button>
                  </div>
                </div>
                <el-table :data="archiveItems" border size="small" max-height="280" class="app-data-table recognize-items-table">
                  <el-table-column prop="itemName" label="检验项目" min-width="140">
                    <template #default="{ row }">
                      <el-input v-model="row.itemName" size="small" placeholder="检验项目名称" />
                    </template>
                  </el-table-column>
                  <el-table-column prop="resultValue" label="结果" width="120">
                    <template #default="{ row }">
                      <el-input v-model="row.resultValue" size="small" />
                    </template>
                  </el-table-column>
                  <el-table-column prop="unit" label="单位" width="88">
                    <template #default="{ row }">
                      <el-input v-model="row.unit" size="small" />
                    </template>
                  </el-table-column>
                  <el-table-column prop="referenceRange" label="参考范围" width="120">
                    <template #default="{ row }">
                      <el-input v-model="row.referenceRange" size="small" />
                    </template>
                  </el-table-column>
                  <el-table-column prop="isAbnormal" label="状态" width="88" align="center">
                    <template #default="{ row }">
                      <el-select v-model="row.isAbnormal" size="small" style="width: 76px">
                        <el-option label="正常" :value="0" />
                        <el-option label="偏高" :value="1" />
                        <el-option label="偏低" :value="-1" />
                      </el-select>
                    </template>
                  </el-table-column>
                  <el-table-column label="操作" width="72" fixed="right" align="center">
                    <template #default="{ $index }">
                      <el-button link type="danger" size="small" @click="removeArchiveItem($index)">删除</el-button>
                    </template>
                  </el-table-column>
                </el-table>
              </el-form-item>
            </template>

            <el-form-item>
              <el-button v-if="uploadMode === 'recognize'" type="primary" :loading="recognizeLoading" :disabled="filesProcessing || uploadSaving" @click="startRecognize">开始识别</el-button>
              <el-button v-if="uploadMode === 'archive'" type="success" :loading="archiveSaving" :disabled="filesProcessing" @click="saveArchiveRecord">保存记录</el-button>
              <el-button v-if="recognizeResult" type="success" :loading="recognizedSaving" :disabled="filesProcessing || archiveSaving" @click="saveRecognizedRecord">
                {{ recognizedRecords.length > 1 ? `保存 ${recognizedRecords.length} 份记录` : '保存记录' }}
              </el-button>
            </el-form-item>
          </el-form>

          <!-- onlyarchivemode: imagePreview -->
          <div v-if="uploadMode === 'archive' && selectedFiles.length > 0" class="archive-preview">
            <el-divider content-position="left">附件预览</el-divider>
            <div class="attachment-images">
              <div v-for="(file, index) in selectedFiles" :key="index" class="attachment-image-wrapper">
                <el-image
                  :src="getFilePreviewUrl(file)"
                  fit="cover"
                  class="attachment-image"
                />
                <span class="attachment-file-name">{{ file.name }}</span>
              </div>
            </div>
          </div>

          <div v-if="recognizeLoading" class="recognize-loading">
            <el-icon class="is-loading" :size="24"><Loading /></el-icon>
            <span>AI 正在提取草稿，请稍候……</span>
          </div>
          <div v-if="recognizeResult" class="recognize-result">
            <el-divider content-position="left">识别草稿——保存前请核对</el-divider>
            <el-alert
              v-if="recognizeWarning"
              :title="recognizeWarning"
              type="warning"
              :closable="false"
              show-icon
              style="margin-bottom: 12px"
            />
            <el-tabs v-if="recognizedRecords.length > 1" v-model="activeRecognizeTab" class="recognize-tabs">
              <el-tab-pane
                v-for="(rec, idx) in recognizedRecords"
                :key="idx"
                :label="getRecordTypeName(rec.recordType) + ' (' + rec.items.length + ')'"
                :name="String(idx)"
              />
            </el-tabs>
            <el-form :disabled="uploadSaving" :model="currentRecognizeRecord" label-width="100px">
              <el-form-item v-if="recognizedRecords.length <= 1" label="检查类型">
                <el-select :disabled="uploadSaving" v-model="currentRecognizeRecord.recordType" style="max-width: 320px">
                  <el-option v-for="(label, val) in recordTypeMap" :key="val" :label="label" :value="val" />
                </el-select>
              </el-form-item>
              <el-form-item v-else label="检查类型">
                <el-tag type="primary">{{ getRecordTypeName(currentRecognizeRecord.recordType) }}</el-tag>
              </el-form-item>
              <el-form-item label="检查日期">
                <el-date-picker v-model="currentRecognizeRecord.recordDate" type="date" value-format="YYYY-MM-DD" style="width: 100%; max-width: 320px" />
              </el-form-item>
              <el-form-item label="医院">
                <el-input :disabled="uploadSaving" v-model="currentRecognizeRecord.hospitalName" style="max-width: 400px" />
              </el-form-item>
              <el-form-item label="医生">
                <el-input :disabled="uploadSaving" v-model="currentRecognizeRecord.doctorName" style="max-width: 320px" />
              </el-form-item>
            </el-form>
            <div class="recognize-items-toolbar">
              <span class="recognize-items-count">共 {{ currentRecognizeRecord.items.length }} 项</span>
              <div class="recognize-items-actions">
                <el-button :disabled="uploadSaving" size="small" @click="dedupeRecognizedItemsLocal">合并重复项</el-button>
                <el-button :disabled="uploadSaving" size="small" type="primary" plain @click="addRecognizedItem">新增一行</el-button>
              </div>
            </div>
            <el-table :data="currentRecognizeRecord.items" border size="small" max-height="280" class="app-data-table recognize-items-table">
              <el-table-column prop="itemName" label="检验项目" min-width="140">
                <template #default="{ row }">
                  <el-input :disabled="uploadSaving" v-model="row.itemName" size="small" placeholder="检验项目名称" />
                </template>
              </el-table-column>
              <el-table-column prop="resultValue" label="检测值" width="120">
                <template #default="{ row }">
                  <el-input :disabled="uploadSaving" v-model="row.resultValue" size="small" />
                </template>
              </el-table-column>
              <el-table-column prop="unit" label="单位" width="88">
                <template #default="{ row }">
                  <el-input :disabled="uploadSaving" v-model="row.unit" size="small" />
                </template>
              </el-table-column>
              <el-table-column prop="referenceRange" label="参考范围" width="120">
                <template #default="{ row }">
                  <el-input :disabled="uploadSaving" v-model="row.referenceRange" size="small" />
                </template>
              </el-table-column>
              <el-table-column prop="isAbnormal" label="状态" width="88" align="center">
                <template #default="{ row }">
                  <el-select :disabled="uploadSaving" v-model="row.isAbnormal" size="small" style="width: 76px">
                    <el-option label="正常" :value="0" />
                    <el-option label="偏高" :value="1" />
                    <el-option label="偏低" :value="-1" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="72" fixed="right" align="center">
                <template #default="{ $index }">
                  <el-button :disabled="uploadSaving" link type="danger" size="small" @click="removeRecognizedItem($index)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </div>



        <!-- Result Trends -->
        <div v-show="activeMenu === 'trend'" class="trend-panel">
          <div class="toolbar control-row-toolbar">
            <el-form :inline="true" class="filter-form">
              <el-form-item label="患者">
                <PatientSelect v-model="trendForm.patientId" placeholder="选择患者" filterable clearable style="width: 220px" :patients="patientList" />
              </el-form-item>
              <el-form-item label="检验项目">
                <el-select
                  v-model="trendForm.itemName"
                  :disabled="!trendForm.patientId"
                  filterable
                  clearable
                  allow-create
                  default-first-option
                  placeholder="选择或输入检验项目"
                  style="width: 220px"
                >
                  <el-option
                    v-for="name in allItemNames"
                    :key="name"
                    :label="name"
                    :value="name"
                  />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="trendLoading" :disabled="!canQueryTrend" @click="loadTrend">
                  <el-icon><Search /></el-icon>查询趋势
                </el-button>
              </el-form-item>
            </el-form>
          </div>
          <div class="trend-query-state" aria-live="polite">
            <p v-if="trendQuery">查询条件： {{ patientIdentity(trendQuery.patientId, trendQuery.patientName) }} · {{ trendQuery.itemName }}</p>
            <p v-if="trendLoading" role="status">正在加载该项目的历史记录…</p>
            <p v-else-if="trendStatus === 'idle'" role="status">{{ trendHint }}</p>
            <p v-else-if="trendStatus === 'empty'">该患者的此检验项目暂无历史记录。</p>
            <div v-else-if="trendStatus === 'error'" role="alert"><p>{{ trendError }}</p><el-button data-testid="retry-trend" :loading="trendLoading" @click="loadTrend">重试查询</el-button></div>
            <p v-if="trendData.length && trendResultQuery">当前结果对应： {{ patientIdentity(trendResultQuery.patientId, trendResultQuery.patientName) }} · {{ trendResultQuery.itemName }}</p>
          </div>
          <p v-if="trendData.length" class="current-review-notice">{{ reviewCopy.trendUnknown }}</p>
          <div v-if="trendData.length > 0" class="trend-chart-wrap">
            <v-chart class="trend-chart" :option="trendChartOption" autoresize />
          </div>
          <div v-if="trendData.length > 0" class="table-wrap">
            <el-table :data="trendData" class="app-data-table" stripe border size="small">
              <el-table-column prop="recordDate" label="检查日期" width="120" />
              <el-table-column prop="itemName" label="检验项目" min-width="140" />
              <el-table-column prop="resultValue" label="检测值" width="120" />
              <el-table-column prop="unit" label="单位" width="88" />
              <el-table-column prop="referenceRange" label="参考范围" width="140" />
              <el-table-column prop="isAbnormal" label="状态" min-width="180" align="center">
                <template #default="{ row }">
                  <el-tag class="trend-status-tag" :type="getTrendStatusType(row)" size="small">{{ getTrendStatusText(row) }}</el-tag>
                  <small class="source-reported-flag">{{ reviewCopy.rawFlags }}: {{ getAbnormalText(row.isAbnormal) }}</small>
                </template>
              </el-table-column>
              <el-table-column prop="hospitalName" label="医院" min-width="160" show-overflow-tooltip />
            </el-table>
          </div>

        </div>

        <!-- Record List / Abnormalrecord -->
        <template v-if="activeMenu === 'list' || activeMenu === 'abnormal'">
        <div class="toolbar control-row-toolbar">
          <el-form :inline="true" :model="filterForm" class="filter-form">
            <el-form-item label="患者">
              <PatientSelect v-model="filterForm.patientId" placeholder="全部患者" filterable clearable style="width: 200px" :patients="patientList" />
            </el-form-item>
            <el-form-item label="检查类型">
              <el-select v-model="filterForm.recordType" placeholder="请选择" clearable>
                <el-option label="血液检查" value="BLOOD" />
                <el-option label="尿液检查" value="URINE" />
                <el-option label="肝功能" value="LIVER" />
                <el-option label="肾功能" value="KIDNEY" />
                <el-option label="骨代谢" value="BONE" />
                <el-option label="铁代谢" value="IRON" />
                <el-option label="影像报告" value="IMAGE" />
                <el-option label="其他" value="OTHER" />
              </el-select>
            </el-form-item>
            <el-form-item label="日期">
              <el-date-picker v-model="filterForm.timeValue" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" />
            </el-form-item>
            <el-form-item label="检验项目">
              <el-input v-model="filterForm.itemName" placeholder="按检验项目名称搜索" clearable />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="loading" @click="queryRecords">
                <el-icon v-if="!loading"><Search /></el-icon>查询
              </el-button>
            </el-form-item>
            <el-form-item><el-checkbox v-model="filterForm.includeInvalidated" :disabled="correctionViewState.locked || correctionViewState.dirty">{{ correctionCopy.includeInvalidated }}</el-checkbox></el-form-item>
            <el-form-item v-if="activeMenu === 'list' && canUpload">
              <el-button type="primary" @click="goUpload">
                <el-icon><Upload /></el-icon>上传报告
              </el-button>
            </el-form-item>
          </el-form>
        </div>

        <p v-if="recordStatus === 'error'" role="alert">{{ reviewCopy.listError }}</p>
        <p v-if="activeMenu === 'abnormal' && hasQualificationExclusions" class="current-review-notice">{{ reviewCopy.excluded }}</p>
        <div ref="correctionSection" class="list-panel" tabindex="-1" v-loading="loading">
          <div class="list-panel-head">
            <div class="list-panel-title">
              <el-icon><FirstAidKit /></el-icon>
              <span>{{ activeMenu === 'abnormal' ? '异常检验记录' : '医疗记录' }}</span>
              <span v-if="displayRecords.length" class="list-count">共 {{ displayRecords.length }} 条</span>
            </div>
          </div>
          <div class="table-wrap">
            <el-table
              :data="displayRecords"
              class="app-data-table app-data-table--list"
              stripe
              style="width: 100%"
            >
              <el-table-column v-if="listColVisible('recordDate')" prop="recordDate" label="日期" min-width="108" />
              <el-table-column v-if="listColVisible('patientName')" prop="patientName" label="患者" min-width="100" show-overflow-tooltip />
              <el-table-column v-if="listColVisible('recordType')" prop="recordType" label="类型" min-width="96" show-overflow-tooltip>
                <template #default="{ row }">
                  <el-tag size="small">{{ getRecordTypeName(row.recordType) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column v-if="listColVisible('hospitalName')" prop="hospitalName" label="医院" min-width="168" show-overflow-tooltip />
              <el-table-column v-if="listColVisible('doctorName')" prop="doctorName" label="医生" min-width="96" show-overflow-tooltip />
              <el-table-column v-if="listColVisible('items')" label="检验项目" min-width="220" show-overflow-tooltip>
                <template #default="{ row }">
                  <span v-if="row.items && row.items.length" class="cell-ellipsis">
                    {{ row.items.map(i => i.itemName).join(', ') }}
                  </span>
                  <span v-else class="text-muted">-</span>
                </template>
              </el-table-column>
              <el-table-column :label="reviewCopy.heading" min-width="260">
                <template #default="{ row }">
                  <div class="current-review-summary"><p>{{ reviewPresentation(row).sourceText }}</p><p>{{ reviewPresentation(row).doctorText }}</p><el-tag :type="reviewPresentation(row).automaticTone">{{ reviewPresentation(row).automaticText }}</el-tag></div>
                </template>
              </el-table-column>
              <el-table-column v-if="listColVisible('abnormal')" label="异常" min-width="72" align="center">
                <template #default="{ row }">
                  <el-tag v-if="hasAbnormal(row)" type="danger" size="small">{{ countAbnormal(row) }}</el-tag>
                  <span v-else-if="!recordAutomaticEligible(row)" class="text-muted">{{ reviewPresentation(row).automaticText }}</span>
                  <span v-else class="text-muted">-</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="168" fixed="right" align="center">
                <template #header>
                  <TableActionHeader v-model="listVisibleCols" :columns="LIST_COLUMN_DEFS" @reset="resetListColumns" />
                </template>
                <template #default="{ row }">
                  <div class="table-actions">
                    <el-button class="medical-record-management-entry" link type="primary" size="small" @click="viewDetail(row)">查看</el-button>
                    <el-button class="medical-record-management-entry" link type="primary" size="small" @click="openCorrection(row)">{{ correctionCopy.listAction }}</el-button>
                    <el-button v-if="!focusedMode" class="medical-record-management-entry" data-testid="medical-review-workflow-launch" link type="primary" size="small" @click="openReviewWorkflow(row)">{{ workflowCopy.managerEntry }}</el-button>
                  </div>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </div>
        </template>
        </div>
      </div>
    </el-main>

    <!-- Upload and Recognizedialog (listpageshortcutentry)  -->
    <el-dialog v-model="uploadDialogVisible" title="上传报告" width="min(800px, 95vw)" :close-on-click-modal="false" destroy-on-close>
      <p class="submission-patient">录入患者：{{ patientIdentity(uploadForm.patientId, uploadForm.patientName) }}</p>
      <el-form :disabled="uploadSaving" :model="uploadForm" label-width="100px">
        <el-form-item label="患者姓名" required>
          <el-input v-model="uploadForm.patientName" placeholder="请输入患者姓名" />
        </el-form-item>
        <el-form-item label="检查类型">
          <el-select v-model="uploadForm.recordType" placeholder="请选择">
            <el-option label="血液检查" value="BLOOD" />
            <el-option label="尿液检查" value="URINE" />
            <el-option label="肝功能" value="LIVER" />
            <el-option label="肾功能" value="KIDNEY" />
            <el-option label="骨代谢" value="BONE" />
            <el-option label="铁代谢" value="IRON" />
            <el-option label="影像报告" value="IMAGE" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item label="报告文件" required>
          <el-upload
            ref="uploadDialogRef"
            drag
            action="#"
            :auto-upload="false"
            :limit="10"
            multiple
            accept="image/*,.pdf,.doc,.docx"
            :file-list="uploadFiles"
                :on-remove="handleFileRemove"
                :disabled="uploadSaving"
                :on-change="handleFileChange"
          >
            <el-icon :size="40"><UploadFilled /></el-icon>
            <div class="upload-text">将文件拖到此处、<em>点击上传</em>或粘贴图片，支持多文件。</div>
            <template #tip>
              <div class="el-upload__tip">支持 JPG、PNG 和 PDF；PDF 最多处理前 30 页。</div>
            </template>
          </el-upload>
          <p v-if="filesProcessing" role="status" aria-live="polite">正在准备照片，请稍候…</p>
          <div v-if="isMobile" class="mobile-upload-actions">
            <el-button type="primary" plain size="small" @click="triggerCameraUpload('dialog')">
              <el-icon><Camera /></el-icon> 拍照上传
            </el-button>
            <el-button type="info" plain size="small" @click="triggerAlbumUpload('dialog')">
              <el-icon><Picture /></el-icon> 从相册选择
            </el-button>
          </div>
        </el-form-item>
      </el-form>

      <div v-if="recognizeLoading" class="recognize-loading">
        <el-icon class="is-loading" :size="24"><Loading /></el-icon>
        <span>AI 正在识别，大文件可能需要 1～3 分钟，请耐心等待……</span>
      </div>

      <div v-if="recognizeResult" class="recognize-result">
        <el-divider content-position="left">AI 识别结果</el-divider>
        <el-form :model="recognizedData" label-width="100px">
          <el-form-item label="检查日期">
            <el-date-picker v-model="recognizedData.recordDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="医院">
            <el-input v-model="recognizedData.hospitalName" />
          </el-form-item>
          <el-form-item label="医生">
            <el-input v-model="recognizedData.doctorName" />
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="recognizedData.remark" type="textarea" :rows="2" />
          </el-form-item>
        </el-form>

        <el-divider content-position="left">检验项目明细</el-divider>
        <div class="recognize-items-toolbar">
          <span class="recognize-items-count">共 {{ recognizedData.items.length }} 项</span>
          <div class="recognize-items-actions">
            <el-button size="small" @click="dedupeRecognizedItemsLocal">合并重复项</el-button>
            <el-button size="small" type="primary" plain @click="addRecognizedItem">新增一行</el-button>
          </div>
        </div>
        <el-table :data="recognizedData.items" border size="small" max-height="300" class="app-data-table recognize-items-table">
          <el-table-column prop="itemName" label="检验项目" min-width="140">
            <template #default="{ row }">
              <el-input v-model="row.itemName" size="small" placeholder="检验项目名称" />
            </template>
          </el-table-column>
          <el-table-column prop="resultValue" label="检测值" width="120">
            <template #default="{ row }">
              <el-input v-model="row.resultValue" size="small" />
            </template>
          </el-table-column>
          <el-table-column prop="unit" label="单位" width="88">
            <template #default="{ row }">
              <el-input v-model="row.unit" size="small" />
            </template>
          </el-table-column>
          <el-table-column prop="referenceRange" label="参考范围" width="120">
            <template #default="{ row }">
              <el-input v-model="row.referenceRange" size="small" />
            </template>
          </el-table-column>
          <el-table-column prop="isAbnormal" label="状态" width="88" align="center">
            <template #default="{ row }">
              <el-select v-model="row.isAbnormal" size="small" style="width: 76px">
                <el-option label="正常" :value="0" />
                <el-option label="偏高" :value="1" />
                <el-option label="偏低" :value="-1" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="72" fixed="right" align="center">
            <template #default="{ $index }">
              <el-button link type="danger" size="small" @click="removeRecognizedItem($index)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <template #footer>
        <el-button @click="uploadDialogVisible = false">取消</el-button>
        <el-button v-if="!recognizeResult" type="primary" :loading="recognizeLoading" :disabled="filesProcessing || uploadSaving" @click="startRecognize">开始识别</el-button>
        <el-button v-else type="success" :loading="recognizedSaving" :disabled="filesProcessing || archiveSaving" @click="saveRecognizedRecord">保存记录</el-button>
      </template>
    </el-dialog>

    <MedicalReviewWorkflowDialog v-if="workflowTarget && !focusedMode" :key="workflowTarget.epoch" :record-id="workflowTarget.recordId" :patient-id="workflowTarget.patientId" :patient-name="knownPatientName(workflowTarget.patientId)" initial-channel="SOURCE" :current-patient-id="currentPatientId" :context-patient-id="filterForm.patientId" :route-key="route.fullPath" :navigation-key="workflowNavigation" :fallback-element="correctionSection" @closed="workflowTarget.closed" @changed="workflowTarget.changed" @view-state="workflowTarget.viewState" />
    <MedicalRecordCorrectionPanel v-if="correctionTarget && !focusedMode" :record-id="correctionTarget.recordId" :patient-id="correctionTarget.patientId" :patient-name="knownPatientName(correctionTarget.patientId)" :current-patient-id="currentPatientId" :route-key="route.fullPath" :fallback-element="correctionSection" @closed="correctionTarget = null" @view-state="Object.assign(correctionViewState, $event)" @changed="loadRecords" @legacy-edit="openLegacyEditor" @legacy-delete="deleteLegacyRecord" @original="openCorrectionOriginal" />

    <!-- Detailsdialog -->
    <el-dialog v-model="detailDialogVisible" :before-close="closeMedicalDetail" @close="closeMedicalDetail" title="医疗记录详情" width="min(900px, 95vw)" destroy-on-close>
      <section v-if="currentRecord" class="current-review-summary" aria-live="polite">
        <h3>{{ reviewCopy.heading }}</h3>
        <p>{{ currentReview.sourceText }}</p><p v-if="currentReview.sourceActorText">{{ currentReview.sourceActorText }}</p>
        <p>{{ currentReview.doctorText }}</p><p v-if="currentReview.doctorActorText">{{ currentReview.doctorActorText }}</p>
        <el-tag :type="currentReview.automaticTone">{{ currentReview.automaticText }}</el-tag>
        <p v-if="currentReview.observationText">{{ currentReview.observationText }}</p><p>{{ reviewCopy.explanation }}</p>
      </section>
      <section v-if="currentRecord"><h4>{{ currentReview.legacyHeading }}</h4><p>{{ correctionCopy.version }} {{ currentRecord.contentVersion }} · {{ correctionCopy.validities[currentRecord.validity] || correctionCopy.validities.UNKNOWN }} · {{ correctionCopy.reviews[currentRecord.verificationStatus] || correctionCopy.null }}</p><p v-if="currentRecord.sourceStatus">{{ correctionCopy.sourceStatuses[currentRecord.sourceStatus] || correctionCopy.sourceStatuses.UNAVAILABLE }}</p><p>{{ correctionCopy.verifiedHelp }}</p><button v-if="!focusedMode" class="medical-record-management-entry" type="button" @click="openCorrection(currentRecord)">{{ correctionCopy.listAction }}</button></section>
      <OriginalImportFacts v-if="currentRecord" :original-import="currentRecord.originalImport" />
      <h3 v-if="currentRecord">当前记录</h3>
      <el-descriptions :column="2" border v-if="currentRecord">
        <el-descriptions-item label="患者">{{ patientIdentity(currentRecord.patientId, currentRecord.patientName) }}</el-descriptions-item>
        <el-descriptions-item label="检查日期">{{ currentRecord.recordDate }}</el-descriptions-item>
        <el-descriptions-item label="检查类型">{{ getRecordTypeName(currentRecord.recordType) }}</el-descriptions-item>
        <el-descriptions-item label="医院">{{ currentRecord.hospitalName }}</el-descriptions-item>
        <el-descriptions-item label="科室">{{ currentRecord.deptName }}</el-descriptions-item>
        <el-descriptions-item label="医生">{{ currentRecord.doctorName }}</el-descriptions-item>
      </el-descriptions>

      <el-divider content-position="left">检验项目明细</el-divider>
      <el-table :data="currentRecord?.items || []" class="app-data-table medical-result-table" stripe>
        <el-table-column prop="itemName" label="检验项目" width="150" />
        <el-table-column prop="resultValue" label="检测值" width="120" />
        <el-table-column prop="unit" label="单位" width="80" />
        <el-table-column prop="referenceRange" label="参考范围" width="150" />
        <el-table-column prop="isAbnormal" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="getRecordFlagType(currentRecord, row.isAbnormal)">{{ getRecordFlagText(currentRecord, row.isAbnormal) }}</el-tag>
            <small class="source-reported-flag">{{ reviewCopy.rawFlags }}: {{ getAbnormalText(row.isAbnormal) }}</small>
          </template>
        </el-table-column>
      </el-table>
      <section class="medical-result-cards" aria-label="检验项目明细">
        <p v-if="!currentRecord?.items?.length" class="medical-result-empty">暂无检验项目</p>
        <article v-for="(item, index) in currentRecord?.items || []" :key="item.id ?? index" class="medical-result-card">
          <h3>{{ item.itemName || '未命名检验项目' }}</h3>
          <dl>
            <div><dt>检测值</dt><dd>{{ item.resultValue === null || item.resultValue === undefined || item.resultValue === '' ? '—' : item.resultValue }}</dd></div>
            <div><dt>单位</dt><dd>{{ item.unit || '—' }}</dd></div>
            <div><dt>参考范围</dt><dd>{{ item.referenceRange || '—' }}</dd></div>
            <div><dt>状态</dt><dd><span class="medical-result-status" :class="'medical-result-status--' + getRecordFlagType(currentRecord, item.isAbnormal)">{{ getRecordFlagText(currentRecord, item.isAbnormal) }}</span></dd></div>
            <div><dt>{{ reviewCopy.rawFlags }}</dt><dd>{{ getAbnormalText(item.isAbnormal) }}</dd></div>
          </dl>
        </article>
      </section>

      <el-divider content-position="left">附件图片</el-divider>
      <div v-if="detailImageAttachments.length" class="attachment-images">
        <el-image
          v-for="(att, index) in detailImageAttachments"
          :key="att.id || index"
          :src="getImageSrc(att)"
          :preview-src-list="getPreviewSrcList(detailImageAttachments)"
          :initial-index="index"
          fit="cover"
          class="attachment-image"
        />
      </div>
      <el-empty v-else description="暂无图片附件，请先保存记录再上传。" :image-size="64" />
      <div v-if="detailOtherAttachments.length" class="detail-other-attachments">
        <div v-for="att in detailOtherAttachments" :key="att.id" class="detail-pdf-item">
          <el-icon><Document /></el-icon>
          <span>{{ att.fileName || 'PDF 附件' }}</span>
          <el-tag size="small" type="info">文件已归档，暂不支持预览</el-tag>
        </div>
      </div>
    </el-dialog>

    <!-- Editdialog -->
    <el-dialog :model-value="editDialogVisible" :key="editDialogKey" @update:model-value="editDialogModelChange" :before-close="editDialogBeforeClose" title="编辑医疗记录" width="min(900px, 95vw)" :close-on-click-modal="false" destroy-on-close>
      <p v-if="editLoading" role="status">正在加载医疗记录…</p>
      <p v-if="editFilesProcessing" role="status">正在处理附件…</p>
      <p class="submission-patient">编辑患者：{{ patientIdentity(editForm.patientId, editForm.patientName) }}</p>
      <el-form :disabled="editLocked" :model="editForm" label-width="100px">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="患者">
              <PatientSelect :disabled="editLocked" v-model="editForm.patientId" placeholder="选择患者" filterable style="width: 100%" :patients="patientList" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="检查日期">
              <el-date-picker :disabled="editLocked" v-model="editForm.recordDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="检查类型">
              <el-select :disabled="editLocked" v-model="editForm.recordType" placeholder="请选择" style="width: 100%">
                <el-option label="血液检查" value="BLOOD" />
                <el-option label="尿液检查" value="URINE" />
                <el-option label="肝功能" value="LIVER" />
                <el-option label="肾功能" value="KIDNEY" />
                <el-option label="骨代谢" value="BONE" />
                <el-option label="铁代谢" value="IRON" />
                <el-option label="影像报告" value="IMAGE" />
                <el-option label="其他" value="OTHER" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="医院">
              <el-input :disabled="editLocked" v-model="editForm.hospitalName" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="医生">
              <el-input :disabled="editLocked" v-model="editForm.doctorName" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="备注">
              <el-input :disabled="editLocked" v-model="editForm.remark" type="textarea" :rows="1" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-divider content-position="left">检验项目明细</el-divider>
      <div class="recognize-items-toolbar">
        <span class="recognize-items-count">共 {{ editItems.length }} 项</span>
        <div class="recognize-items-actions">
          <el-button :disabled="editLocked" size="small" type="primary" plain @click="addEditItem">新增一行</el-button>
        </div>
      </div>
      <el-table :data="editItems" border size="small" max-height="300" class="app-data-table recognize-items-table">
        <el-table-column prop="itemName" label="检验项目" min-width="140">
          <template #default="{ row }">
            <el-input :disabled="editLocked" v-model="row.itemName" size="small" placeholder="检验项目名称" />
          </template>
        </el-table-column>
        <el-table-column prop="resultValue" label="检测值" width="120">
          <template #default="{ row }">
            <el-input :disabled="editLocked" v-model="row.resultValue" size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="unit" label="单位" width="88">
          <template #default="{ row }">
            <el-input :disabled="editLocked" v-model="row.unit" size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="referenceRange" label="参考范围" width="120">
          <template #default="{ row }">
            <el-input :disabled="editLocked" v-model="row.referenceRange" size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="isAbnormal" label="状态" width="88" align="center">
          <template #default="{ row }">
            <el-select :disabled="editLocked" v-model="row.isAbnormal" size="small" style="width: 76px">
              <el-option label="正常" :value="0" />
              <el-option label="偏高" :value="1" />
              <el-option label="偏低" :value="-1" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="72" fixed="right" align="center">
          <template #default="{ $index }">
            <el-button :disabled="editLocked" link type="danger" size="small" @click="removeEditItem($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-divider content-position="left">附件图片</el-divider>
      <el-upload
        :key="editSession"
        :disabled="editLocked"
        ref="editAttachmentUploadRef"
        action="#"
        :auto-upload="false"
        :limit="10"
        multiple
        accept="image/*,.pdf"
        :on-change="editAttachmentChange"
        :show-file-list="false"
        class="edit-attachment-upload"
      >
        <el-button :disabled="editLocked" type="primary" plain size="small">
          <el-icon><Upload /></el-icon> 上传新附件
        </el-button>
        <template #tip>
          <div class="el-upload__tip">可上传报告图片作为附件归档，支持 JPG、PNG、PDF。</div>
        </template>
      </el-upload>

      <template v-if="editAttachments.length > 0">
        <div class="attachment-images">
          <div v-for="(att, index) in editAttachments" :key="att.id || index" class="attachment-image-wrapper">
            <el-image
              :src="getImageSrc(att)"
              :preview-src-list="getPreviewSrcList(editAttachments)"
              :initial-index="index"
              fit="cover"
              class="attachment-image"
            />
            <el-button
              :disabled="editLocked"
              type="danger"
              size="small"
              circle
              class="attachment-delete-btn"
              @click="removeEditAttachment(index)"
            >
              ×
            </el-button>
          </div>
        </div>
      </template>

      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button :disabled="editLocked || editFilesProcessing" :loading="editSaving" type="primary" @click="saveEditRecord">保存</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import PatientSelect from '@/components/PatientSelect.vue';
import MedicalReviewWorkflowDialog from '@/components/medical-record/MedicalReviewWorkflowDialog.vue';
import { medicalReviewWorkflowCopy as workflowCopy } from '@/components/medical-record/medicalReviewWorkflowCopy';
import MedicalRecordCorrectionPanel from '@/components/medical-record/MedicalRecordCorrectionPanel.vue';
import { medicalRecordCopy as correctionCopy } from '@/components/medical-record/medicalRecordCorrectionCopy';
import OriginalImportFacts from '@/components/OriginalImportFacts.vue';
import { formatPatientIdentity } from '@/utils/patientPresentation';
import { useFocusedCareSource } from '@/composables/useFocusedCareSource';
import { localDateKey } from '@/utils/familyHealth';
import { dedupeRecognizedItems } from '@/utils/medicalRecordItems';
import { medicalReviewPresentation } from '@/utils/medicalReviewQualification';
import recordsCareSmall from '@/assets/illustrations/records-care-small.webp';
import recordsCare from '@/assets/illustrations/records-care.webp';
import { ref, reactive, computed, onMounted, onUnmounted, watch, inject, nextTick } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { captureAuthSession, isAuthSessionCurrent, readPermissionCache, AUTH_STORAGE_KEYS } from '@/utils/authSession';
import { canAccessWorkspace } from '@/utils/workspaceAccess';
import { ElMessage, ElMessageBox } from 'element-plus';
import { UploadFilled, Loading, Search, Upload, Setting, Camera, Picture, Document } from '@element-plus/icons-vue';
import * as api from '../api/medicalRecord.js';
import { getPatientNames } from '@/api/patient';
import { useCurrentPatient } from '@/composables/useCurrentPatient';

import { use } from 'echarts/core';
import { CanvasRenderer } from 'echarts/renderers';
import { LineChart as EchartsLineChart } from 'echarts/charts';
import { GridComponent, TooltipComponent, LegendComponent, TitleComponent } from 'echarts/components';
import VChart from '@/components/HealthChart.vue';

import TableActionHeader from '@/components/TableActionHeader.vue';
import { useTableColumns } from '@/composables/useTableColumns';
import { useMobile } from '@/composables/useMobile';
import { compressImageFile, formatFileSize, isImageFile } from '@/utils/imageCompress';

use([CanvasRenderer, EchartsLineChart, GridComponent, TooltipComponent, LegendComponent, TitleComponent]);

const LIST_COLUMN_DEFS = [
  { key: 'recordDate', label: '日期' },
  { key: 'patientName', label: '患者' },
  { key: 'recordType', label: '类型' },
  { key: 'hospitalName', label: '医院', default: false },
  { key: 'doctorName', label: '医生', default: false },
  { key: 'items', label: '检验项目' },
  { key: 'abnormal', label: '异常' }
];
const { visibleKeys: listVisibleCols, isVisible: listColVisible, resetColumns: resetListColumns } =
  useTableColumns('medical-record-list', LIST_COLUMN_DEFS);

const { currentPatientId } = useCurrentPatient();

const filterForm = reactive({
  patientId: currentPatientId.value,
  patientName: '',
  recordType: '',
  timeValue: '',
  itemName: '',
  includeInvalidated: false
});

const route = useRoute();
const router = useRouter();
const permissionMenus = inject('userMenus', ref([]));
const canUpload = computed(() => {
  permissionMenus.value;
  const permissions = readPermissionCache() || {};
  return canAccessWorkspace('/medical-record?tab=upload', permissions.menuPaths, permissions.roleCodes);
});
const menuTabs = ['list', 'upload', 'abnormal', 'trend'];
const activeMenu = ref(menuTabs.includes(route.query.tab) ? route.query.tab : 'list');
watch(() => route.query.tab, (tab) => {
  activeMenu.value = menuTabs.includes(tab) ? tab : 'list';
}, { flush: 'sync' });

const { isMobile } = useMobile();
const records = ref([]);
const uploadDialogVisible = ref(false);
const detailDialogVisible = ref(false);
const uploadRef = ref(null);
const uploadDialogRef = ref(null);
const editAttachmentUploadRef = ref(null);
const currentRecord = ref(null);
const correctionTarget = ref(null), correctionSection = ref(null);
const correctionViewState = reactive({ locked: false, dirty: false, validity: null });
watch(correctionTarget, target => { if (!target) Object.assign(correctionViewState, { locked: false, dirty: false, validity: null }); }, { flush: 'sync' });
const recognizeLoading = ref(false);
const recognizeResult = ref(false);
const recognizeWarning = ref('');
const archiveSaving = ref(false);
const uploadFiles = ref([]);
const selectedFiles = computed(() => uploadFiles.value.filter(file => file.prepared).map(file => file.prepared));
const filesProcessing = computed(() => uploadFiles.value.some(file => !file.prepared));
const recognizedSaving = ref(false);
const uploadSaving = computed(() => archiveSaving.value || recognizedSaving.value);
let uploadVersion = 0;
let resettingUpload = false;
const uploadPreviewUrls = new Map();
const loading = ref(false);
const editDialogVisible = ref(false);
const editSession = ref(0);
const editDialogKey = ref(0);
const editLoading = ref(false), editReady = ref(false), editSaving = ref(false);
const editPendingAttachments = ref(0);
const editFilesProcessing = computed(() => editPendingAttachments.value > 0);
const editLocked = computed(() => editLoading.value || !editReady.value || editSaving.value);
let editSaveRequest = 0, editDisposed = false, editAuthority = null;

function invalidateEditDialog() {
  editAuthority?.controller.abort(); editAuthority = null;
  editSession.value++;
  editSaveRequest++;
  editLoading.value = false;
  editReady.value = false;
  editSaving.value = false;
  editPendingAttachments.value = 0;
}

function isCurrentEdit(session) {
  return !editDisposed && editDialogVisible.value && session === editSession.value && !!editAuthority
    && isAuthSessionCurrent(editAuthority.auth) && editAuthority.auth.actorId === localStorage.getItem('userId')
    && editAuthority.patient === currentPatientId.value && editAuthority.path === route.fullPath
    && editAuthority.permission === JSON.stringify(readPermissionCache());
}

// Element Plus emits model=false only after its leave transition. Invalidate
// immediately at close-start and keep an older dialog's model event from closing
// a replacement, even before Vue has mounted that replacement's keyed instance.
const editDialogBeforeClose = computed(() => {
  const session = editDialogKey.value;
  return done => {
    if (isCurrentEdit(session)) editDialogVisible.value = false;
    done();
  };
});
const editDialogModelChange = computed(() => {
  const key = editDialogKey.value;
  return visible => {
    if (!editDisposed && key === editDialogKey.value) editDialogVisible.value = visible;
  };
});

// The keyed upload widget retains the originating callback even if Element Plus
// delivers its queued change event after another editor has already opened.
const editAttachmentChange = computed(() => {
  const session = editSession.value;
  return file => handleEditAttachmentChange(file, session);
});
watch(editDialogVisible, visible => { if (!visible) invalidateEditDialog(); }, { flush: 'sync' });
onUnmounted(() => { editDisposed = true; invalidateEditDialog(); });
const editForm = reactive({
  id: null,
  patientId: currentPatientId.value,
  patientName: '',
  recordDate: '',
  recordType: 'BLOOD',
  hospitalName: '',
  doctorName: '',
  remark: ''
});
const editItems = ref([]);
const editAttachments = ref([]);

const patientList = ref([]);
function patientLabel(patient) { return formatPatientIdentity(patient); }
function patientIdentity(id, fallback = '') {
  const patient = patientList.value.find(p => String(p.id) === String(id));
  return patientLabel(patient || { id, patientName: fallback });
}


const uploadForm = reactive({
  patientId: currentPatientId.value,
  patientName: '',
  recordType: ''
});

const uploadMode = ref('recognize');

const archiveForm = reactive({
  recordDate: '',
  hospitalName: '县人民医院',
  doctorName: '',
  remark: ''
});

const archiveItems = ref([]);

const recognizedData = reactive({
  recordDate: '',
  hospitalName: '',
  doctorName: '',
  remark: '',
  items: []
});

const recognizedRecords = ref([]);
const activeRecognizeTab = ref('0');

const currentRecognizeRecord = computed(() => {
  const idx = Number(activeRecognizeTab.value) || 0;
  if (!recognizedRecords.value.length) {
    return {
      recordType: uploadForm.recordType || 'BLOOD',
      recordDate: recognizedData.recordDate,
      hospitalName: recognizedData.hospitalName,
      doctorName: recognizedData.doctorName,
      remark: '',
      items: recognizedData.items
    };
  }
  return recognizedRecords.value[idx] || recognizedRecords.value[0];
});

const trendForm = reactive({
  patientId: currentPatientId.value,
  patientName: '',
  itemName: ''
});
const displayedPatientId = computed(() => activeMenu.value === 'trend' ? trendForm.patientId : currentPatientId.value);
const canQueryTrend = computed(() => !!trendForm.patientId && !!trendForm.itemName?.trim());
const trendHint = computed(() => {
  if (!trendForm.patientId) return '请选择患者后查看检验项目。';
  if (!canQueryTrend.value) return '请选择或输入检验项目。';
  return '点击“查询趋势”查看该项目的历史记录。';
});
const trendData = ref([]);
const trendLoading = ref(false);
const trendStatus = ref('idle'), trendError = ref(''), trendQuery = ref(null), trendResultQuery = ref(null);
const allItemNames = ref([]);
const recordStatus = ref('idle');
const workflowTarget = ref(null), workflowViewState = reactive({ locked: false, dirty: false });
const workflowNavigation = computed(() => JSON.stringify([filterForm, activeMenu.value]));
let workflowEpoch = 0, workflowListOwner = null;
function retireReviewWorkflow() { workflowEpoch++; workflowTarget.value = null; Object.assign(workflowViewState, { locked: false, dirty: false }); }
function openReviewWorkflow(row) {
  const owner = workflowListOwner;
  if (!owner || !ownsMedicalRead(owner) || owner.menus !== JSON.stringify(permissionMenus.value) || focusedMode.value || recordStatus.value !== 'loaded' || !records.value.includes(row)
      || !Number.isSafeInteger(row?.id) || row.id < 1 || !(row.patientId == null || Number.isSafeInteger(row.patientId) && row.patientId > 0)
      || workflowTarget.value || uploadDialogVisible.value || editDialogVisible.value || detailDialogVisible.value || correctionTarget.value) return;
  const epoch = ++workflowEpoch, navigation = workflowNavigation.value; let refreshNeeded = false;
  const owned = () => epoch === workflowEpoch && workflowTarget.value?.epoch === epoch && ownsMedicalRead(owner) && owner.menus === JSON.stringify(permissionMenus.value) && workflowNavigation.value === navigation && !focusedMode.value;
  workflowTarget.value = { epoch, recordId: row.id, patientId: row.patientId ?? null,
    changed: payload => { if (owned() && payload && Object.keys(payload).length === 3 && payload.recordId === row.id && ['SOURCE', 'DOCTOR'].includes(payload.channel) && Number.isSafeInteger(payload.decisionVersion) && payload.decisionVersion > 0) refreshNeeded = true; },
    viewState: payload => { if (owned() && payload && Object.keys(payload).length === 2 && typeof payload.locked === 'boolean' && typeof payload.dirty === 'boolean') Object.assign(workflowViewState, payload); },
    closed: payload => { if (!owned() || !payload || Object.keys(payload).length !== 1 || typeof payload.retired !== 'boolean') return; const refresh = refreshNeeded && !payload.retired; refreshNeeded = false; retireReviewWorkflow(); if (refresh) void loadRecords(); }
  };
}
watch(workflowNavigation, retireReviewWorkflow, { flush: 'sync' });
const reviewCopy = {
  "heading": "当前来源与审核",
  "explanation": "来源核验与已记录的 DOCTOR 审核不构成诊断或临床适用性判断",
  "excluded": "待核对、已变更、已失效或资格不可用的记录未计入当前自动异常指标。空列表不代表临床正常；可在医疗记录中查看所有有权访问的来源原始标记。",
  "rawFlags": "来源报告的原始标记",
  "trendUnknown": "趋势响应未提供独立 SOURCE／DOCTOR 审核详情。原始历史数值的兼容显示不代表当前审核资格。",
  "notPlotted": "未绘图；无法核实当前资格",
  "listError": "无法加载当前记录，请重新查询。",
  "trendError": "查询失败，请重试此患者和检验项目。",
  "trendDenied": "访问权限已变化，先前的趋势结果已清除。请重试以核验当前权限。",
  "namesError": "无法加载检验项目列表，仍可手动输入项目"
};
const reviewPresentation = record => medicalReviewPresentation(record?.reviewSummary, 'zh');
const currentReview = computed(() => reviewPresentation(currentRecord.value));
let recordListRequest = 0, trendRequest = 0, itemNamesRequest = 0, patientNamesRequest = 0;
let listController = null, trendController = null, itemNamesController = null;
let medicalReadDisposed = false, detailReadEpoch = 0, detailController = null;
function captureMedicalReadOwner() {
  return { auth: { ...captureAuthSession(), actorId: localStorage.getItem('userId') }, patient: currentPatientId.value,
    path: route.fullPath, permission: JSON.stringify(readPermissionCache()) };
}
function ownsMedicalRead(owner) {
  return !medicalReadDisposed && owner.patient === currentPatientId.value && owner.path === route.fullPath
    && owner.permission === JSON.stringify(readPermissionCache()) && isAuthSessionCurrent(owner.auth)
    && owner.auth.actorId === localStorage.getItem('userId');
}
function invalidateRecords() {
  workflowListOwner = null; retireReviewWorkflow();
  recordListRequest++; listController?.abort(); listController = null;
  records.value = []; loading.value = false; recordStatus.value = 'idle';
}
function invalidateTrend() {
  trendRequest++; trendController?.abort(); trendController = null;
  trendData.value = []; trendLoading.value = false;
  trendStatus.value = 'idle'; trendError.value = ''; trendQuery.value = null; trendResultQuery.value = null;
}
function invalidateItemNames() {
  itemNamesRequest++; itemNamesController?.abort(); itemNamesController = null; allItemNames.value = [];
}
function invalidatePatientNames() { patientNamesRequest++; patientList.value = []; }
function invalidateMedicalReads() { invalidateRecords(); invalidateTrend(); invalidateItemNames(); invalidatePatientNames(); }
// Register context retirement before the focused-source watcher starts a replacement read.
watch(currentPatientId, invalidateMedicalContext, { flush: 'sync' });
watch(() => route.fullPath, invalidateMedicalContext, { flush: 'sync' });
watch(permissionMenus, invalidateMedicalContext, { deep: true, flush: 'sync' });
watch(() => [trendForm.patientId, trendForm.patientName, trendForm.itemName], invalidateTrend, { flush: 'sync' });
watch(() => trendForm.patientId, () => {
  // 患者变化后不沿用上一个人的项目及趋势，原请求也不能回填候选项。
  trendForm.patientName = '';
  trendForm.itemName = '';
  invalidateItemNames();
}, { flush: 'sync' });
watch(() => [filterForm.patientId, filterForm.patientName, filterForm.recordType, filterForm.timeValue, filterForm.itemName], () => {
  invalidateRecords(); clearMedicalDetail();
}, { flush: 'sync' });

const recordTypeMap = {
  BLOOD: '血液检查',
  URINE: '尿液检查',
  LIVER: '肝功能',
  KIDNEY: '肾功能',
  BONE: '骨代谢',
  IRON: '铁代谢',
  IMAGE: '影像报告',
  OTHER: '其他'
};

function getRecordTypeName(type) {
  return recordTypeMap[type] || type;
}

function fileToBase64(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = (e) => {
      const result = e.target.result;
      // goremove data:image/xxx;base64, before suffix, onlykeeppure base64
      const base64 = result.includes(',') ? result.split(',')[1] : result;
      resolve(base64);
    };
    reader.onerror = reject;
    reader.readAsDataURL(file);
  });
}

function attachmentMimeType(att) {
  const name = (att.fileName || '').toLowerCase();
  if (name.endsWith('.png')) return 'image/png';
  if (name.endsWith('.gif')) return 'image/gif';
  if (name.endsWith('.webp')) return 'image/webp';
  if (name.endsWith('.bmp')) return 'image/bmp';
  if (name.endsWith('.pdf') || att.fileType === 'PDF') return 'application/pdf';
  return 'image/jpeg';
}

function getImageSrc(att) {
  if (!att?.fileContent) return '';
  const raw = String(att.fileContent).trim();
  if (raw.startsWith('data:')) return raw;
  return `data:${attachmentMimeType(att)};base64,${raw}`;
}

function getPreviewSrcList(attachments) {
  return (attachments || [])
    .map(att => getImageSrc(att))
    .filter(Boolean);
}

function removeEditAttachment(index) {
  if (editLocked.value || !isCurrentEdit(editSession.value)) return;
  editAttachments.value.splice(index, 1);
}

async function handleEditAttachmentChange(file, session = editSession.value) {
  if (!isCurrentEdit(session) || editLocked.value || !file?.raw) return;
  const rawFile = file.raw;
  editPendingAttachments.value++;
  try {
    const base64 = await fileToBase64(rawFile);
    if (!isCurrentEdit(session)) return;
    editAttachments.value.push({
      fileName: rawFile.name,
      fileType: rawFile.name.toLowerCase().endsWith('.pdf') ? 'PDF' : 'IMAGE',
      fileSize: rawFile.size,
      fileContent: base64
    });
    ElMessage.success('附件已添加');
  } catch (e) {
    if (isCurrentEdit(session)) ElMessage.error('附件处理失败：' + e.message);
  } finally {
    if (isCurrentEdit(session)) editPendingAttachments.value--;
  }
}

const pageTitle = computed(() => {
  const map = {
    list: '医疗记录',
    upload: '上传并识别',
    abnormal: '异常结果',
    trend: '指标趋势'
  };
  return map[activeMenu.value] || '医疗记录';
});

const pageSubtitle = computed(() => {
  const map = {
    list: '管理历史报告并核对导入数据质量。',
    upload: '上传报告，并在保存前审核 AI 提取的草稿。',
    abnormal: '集中跟进已标记为偏高或偏低的结果。',
    trend: '跟踪选定检验指标随时间的变化。'
  };
  return map[activeMenu.value] || '';
});

const displayRecords = computed(() => {
  let list = records.value;
  if (activeMenu.value === 'abnormal') {
    list = list.filter(hasAbnormal);
  }
  if (filterForm.itemName && filterForm.itemName.trim()) {
    const keyword = filterForm.itemName.trim();
    list = list.filter(r => r.items?.some(i => i.itemName?.includes(keyword)));
  }
  return list;
});

const detailImageAttachments = computed(() => {
  const list = currentRecord.value?.attachments || [];
  return list.filter(att => att.fileType !== 'PDF' && getImageSrc(att));
});

const detailOtherAttachments = computed(() => {
  const list = currentRecord.value?.attachments || [];
  return list.filter(att => att.fileType === 'PDF' || !getImageSrc(att));
});



function hasPlotContract(row) {
  return row?.managed === true || ['plotEligible', 'numericValue', 'plotReason'].some(key => Object.prototype.hasOwnProperty.call(row || {}, key));
}
function legacyTrendShape(row) {
  return row?.managed === false && row.validity === 'UNTRACKED' && row.sourceStatus === 'UNTRACKED';
}
function trendNumericValue(row) {
  if (hasPlotContract(row)) {
    if (!['plotEligible', 'numericValue', 'plotReason'].every(key => Object.prototype.hasOwnProperty.call(row, key))
      || row.plotEligible !== true || row.plotReason !== null || row.sourceStatus !== 'CURRENT'
      || !(row.managed === true && row.validity === 'ACTIVE' || row.managed === false && row.validity === 'UNTRACKED')
      || typeof row.numericValue !== 'number' || !Number.isFinite(row.numericValue)) return null;
    return row.numericValue;
  }
  if (!legacyTrendShape(row)) return null;
  const value = parseFloat(String(row.resultValue).replace(/[^0-9.]/g, ''));
  return isNaN(value) ? null : value;
}
const trendChartOption = computed(() => {
  const dates = trendData.value.map(d => d.recordDate);
  const hasManaged = trendData.value.some(hasPlotContract);
  const values = trendData.value.map(trendNumericValue);
  const unit = trendData.value[0]?.unit || '';
  return {
    tooltip: { trigger: 'axis', confine: true },
    legend: { bottom: 0 },
    grid: { left: '3%', right: '4%', bottom: '12%', containLabel: true },
    toolbox: isMobile.value ? undefined : { feature: { saveAsImage: {} } },
    xAxis: { type: 'category', data: dates, axisLabel: { rotate: isMobile.value ? 45 : 30, fontSize: 11 } },
    yAxis: { type: 'value', scale: true, name: unit },
    series: [{
      name: trendForm.itemName || '检测值',
      type: 'line',
      data: values,
      smooth: true,
      connectNulls: !hasManaged,
      itemStyle: { color: '#6366f1' },
      label: { show: true, position: 'top', fontSize: 11, formatter: p => p.value }
    }]
  };
});

function handleMenuSelect(index) {
  activeMenu.value = index;
  if (index === 'list' || index === 'abnormal') {
    loadRecords();
  }
}

async function goUpload() {
  if (!canUpload.value) return;
  const failure = await router.push({ path: route.path, query: { tab: 'upload' } });
  if (!failure && route.query.tab === 'upload') resetUploadState();
}

function invalidateUploadResult() {
  uploadVersion++;
  recognizeLoading.value = false;
  archiveSaving.value = false;
  recognizedSaving.value = false;
  recognizeResult.value = false;
  recognizeWarning.value = '';
  recognizedRecords.value = [];
  activeRecognizeTab.value = '0';
}

function resetUploadState(patientId = currentPatientId.value) {
  resettingUpload = true;
  invalidateUploadResult();
  uploadForm.patientId = patientId;
  uploadForm.patientName = '';
  uploadForm.recordType = '';
  uploadMode.value = 'recognize';
  archiveForm.recordDate = '';
  archiveForm.hospitalName = '潢川县人民医院';
  archiveForm.doctorName = '';
  archiveForm.remark = '';
  archiveItems.value = [];
  recognizedRecords.value = [];
  activeRecognizeTab.value = '0';
  recognizedData.items = [];
  recognizedData.recordDate = '';
  recognizedData.hospitalName = '潢川县人民医院';
  recognizedData.doctorName = '';
  recognizedData.remark = '';
  recognizeResult.value = false;
  recognizeWarning.value = '';
  releaseUploadPreviews();
  uploadFiles.value = [];
  uploadRef.value?.clearFiles();
  uploadDialogRef.value?.clearFiles();
  resettingUpload = false;
}

function buildRecognizeRecordFromApi(rec) {
  const today = localDateKey();
  return reactive({
    recordType: rec.recordType || uploadForm.recordType || 'BLOOD',
    recordDate: rec.checkDate || rec.recordDate || today,
    hospitalName: rec.hospitalName || '',
    doctorName: rec.doctorName || '',
    remark: rec.remark || '',
    items: mapRecognizedItemsFromApi(rec.items)
  });
}

function applyOcrResultToRecords(data) {
  const today = localDateKey();
  if (data.records && data.records.length > 0) {
    recognizedRecords.value = data.records.map(r => buildRecognizeRecordFromApi(r));
  } else {
    recognizedRecords.value = [buildRecognizeRecordFromApi({
      recordType: data.recordType,
      checkDate: data.checkDate,
      hospitalName: data.hospitalName,
      doctorName: data.doctorName,
      items: data.items
    })];
  }
  activeRecognizeTab.value = '0';
  const first = recognizedRecords.value[0];
  if (first) {
    recognizedData.recordDate = first.recordDate || today;
    recognizedData.hospitalName = first.hospitalName;
    recognizedData.doctorName = first.doctorName;
    if (first.recordType) uploadForm.recordType = first.recordType;
  }
}

function recordAutomaticEligible(record) {
  const presentation = reviewPresentation(record);
  if (presentation.mode === 'PARTICIPANT') return presentation.automaticInputEligible === true && presentation.sourceStatus === 'CURRENT';
  if (presentation.mode !== 'NONE') return false;
  return !(record.managed === true && (record.sourceStatus !== 'CURRENT' || record.validity !== 'ACTIVE' || record.verificationStatus !== 'VERIFIED'));
}
function hasAbnormal(record) {
  return recordAutomaticEligible(record) && record.items?.some(i => i.isAbnormal === -1 || i.isAbnormal === 1);
}
function countAbnormal(record) {
  return recordAutomaticEligible(record) ? record.items?.filter(i => i.isAbnormal === -1 || i.isAbnormal === 1).length || 0 : 0;
}
const hasQualificationExclusions = computed(() => records.value.some(record => !recordAutomaticEligible(record)));
function getRecordFlagType(record, flag) {
  return recordAutomaticEligible(record) ? getAbnormalType(flag) : 'info';
}
function getRecordFlagText(record, flag) {
  return recordAutomaticEligible(record) ? getAbnormalText(flag) : reviewPresentation(record).automaticText;
}
function getTrendStatusType(row) {
  return trendNumericValue(row) === null ? 'info' : getAbnormalType(row.isAbnormal);
}
function getTrendStatusText(row) {
  if (trendNumericValue(row) !== null) return getAbnormalText(row.isAbnormal);
  if (hasPlotContract(row)) {
    const labels = {"SOURCE_CHANGED": "来源已变更", "SOURCE_INVALIDATED": "来源已失效", "SOURCE_REVIEW_REQUIRED": "来源待核对", "SOURCE_UNAVAILABLE": "来源资格不可用", "UNIT_UNKNOWN": "未绘图：单位未知", "UNIT_MIXED": "未绘图：单位不同", "VALUE_NOT_PLOTTABLE": "仅显示文本：无法绘图"};
    if (row.plotEligible !== false || !['plotEligible', 'numericValue', 'plotReason'].every(key => Object.prototype.hasOwnProperty.call(row, key))) return reviewCopy.notPlotted;
    const reason = row.sourceStatus !== 'CURRENT' ? row.sourceStatus : row.plotReason;
    return labels[reason] || reviewCopy.notPlotted;
  }
  return legacyTrendShape(row) ? getAbnormalText(row.isAbnormal) : reviewCopy.notPlotted;
}

function getAbnormalType(status) {
  if (status === 1) return 'danger';
  if (status === -1) return 'warning';
  return status === 0 ? 'success' : 'info';
}

function getAbnormalText(status) {
  if (status === 1) return '偏高';
  if (status === -1) return '偏低';
  return status === 0 ? '正常' : '未知';
}


function mapRecognizedItemsFromApi(items) {
  return dedupeRecognizedItems((items || []).map(item => ({
    itemName: item.itemName,
    resultValue: item.resultValue,
    unit: item.unit,
    referenceRange: item.referenceRange,
    isAbnormal: item.isAbnormal
  })));
}

function removeRecognizedItem(index) {
  currentRecognizeRecord.value.items.splice(index, 1);
}

function addRecognizedItem() {
  currentRecognizeRecord.value.items.push({
    itemName: '',
    resultValue: '',
    unit: '',
    referenceRange: '',
    isAbnormal: 0
  });
}

// 聚焦证据只走原窄权限读取；患者冲突不切换档案，也不升级到普通详情、历史或写接口。
function validMedicalRecordBody(record) {
  return !!record && typeof record === 'object' && !Array.isArray(record)
    && ['items', 'attachments'].every(key => record[key] == null || Array.isArray(record[key])
      && record[key].every(value => !!value && typeof value === 'object' && !Array.isArray(value)))
    && (record.items == null || record.items.every(item => item.itemName == null || typeof item.itemName === 'string'))
    && (record.attachments == null || record.attachments.every(file => file.fileName == null || typeof file.fileName === 'string'));
}
async function readFocusedMedicalSource(source, options) {
  if (Number(source.patientId) !== Number(currentPatientId.value)) throw new Error('PATIENT_CONTEXT_CONFLICT');
  const result = await api.getRecord(source.sourceId, source.patientId, { ...options, includeImportFacts: true });
  if (result.code !== 200 || !validMedicalRecordBody(result.data)) throw new Error('INVALID_DETAIL');
  return result;
}
const sourceFocus=useFocusedCareSource(route,currentPatientId,readFocusedMedicalSource,'MEDICAL_RECORD');
const focusedMode=sourceFocus.attempted;
const focusedPatientConflict = computed(() => !!sourceFocus.locator.value && Number(sourceFocus.locator.value.patientId) !== Number(currentPatientId.value));
watch(()=>sourceFocus.state.record,record=>{currentRecord.value=record;detailDialogVisible.value=!!record;},{flush:'sync'});
watch(focusedMode, () => {
  clearMedicalDetail(); invalidateMedicalReads(); uploadDialogVisible.value = false; editDialogVisible.value = false;
}, { flush: 'sync' });
watch(() => route.fullPath, () => {
  if (!focusedMode.value && route.fullPath?.split('?')[0] === '/medical-record') {
    loadPatientList();
    if (['list', 'abnormal'].includes(activeMenu.value)) loadRecords();
  }
});

function dedupeRecognizedItemsLocal() {
  const rec = currentRecognizeRecord.value;
  const before = rec.items.length;
  rec.items = dedupeRecognizedItems(rec.items);
  const removed = before - rec.items.length;
  if (removed > 0) {
    ElMessage.success(`已合并 ${removed} 个重复项目`);
  } else {
    ElMessage.info('当前没有可合并的重复项目');
  }
}

onUnmounted(() => { medicalReadDisposed = true; invalidateMedicalReads(); });
function queryRecords() {
  // 筛选变化会同步取消旧查询。仅拦截当前条件的重复点击，保存后仍直接刷新列表。
  if (!loading.value) return loadRecords();
}
async function loadRecords() {
  if (focusedMode.value || medicalReadDisposed) return;
  invalidateRecords();
  const request = recordListRequest, owner = captureMedicalReadOwner(), params = { ...filterForm };
  const controller = new AbortController(); listController = controller;
  const isCurrent = () => request === recordListRequest && listController === controller && !controller.signal.aborted
    && ownsMedicalRead(owner) && !focusedMode.value && Object.keys(params).every(key => params[key] === filterForm[key]);
  if (!owner.auth.token) return;
  loading.value = true; recordStatus.value = 'loading';
  try {
    const res = await api.listRecords(params, { expectedAuth: owner.auth, signal: controller.signal });
    if (!isCurrent()) return;
    if (res.code !== 200 || !Array.isArray(res.data) || res.data.some(row => !validMedicalRecordBody(row)
      || !Number.isSafeInteger(row.id) || row.id <= 0)) throw new Error('INVALID_RECORD_LIST');
    records.value = res.data; recordStatus.value = 'loaded'; workflowListOwner = { ...owner, menus: JSON.stringify(permissionMenus.value) };
  } catch {
    if (isCurrent()) { records.value = []; recordStatus.value = 'error'; }
  } finally { if (isCurrent()) loading.value = false; }
}
function failTrend(error) {
  trendData.value = []; trendResultQuery.value = null;
  const denied = [401, 403].includes(Number(error?.response?.status || error?.code));
  trendStatus.value = 'error'; trendError.value = denied ? reviewCopy.trendDenied : reviewCopy.trendError;
}
async function loadTrend() {
  if (focusedMode.value || medicalReadDisposed) return;
  invalidateTrend();
  if (!canQueryTrend.value) return;
  trendForm.patientName = knownPatientName(trendForm.patientId);
  trendForm.itemName = trendForm.itemName.trim();
  const request = trendRequest, owner = captureMedicalReadOwner(), params = { ...trendForm };
  const controller = new AbortController(); trendController = controller;
  const isCurrent = () => request === trendRequest && trendController === controller && !controller.signal.aborted
    && ownsMedicalRead(owner) && !focusedMode.value && Object.keys(params).every(key => params[key] === trendForm[key]);
  if (!owner.auth.token) return;
  trendQuery.value = { ...params }; trendStatus.value = 'loading'; trendLoading.value = true;
  try {
    const res = await api.getItemTrend(params.patientId, params.patientName, params.itemName, { expectedAuth: owner.auth, signal: controller.signal });
    if (!isCurrent()) return;
    if (res.code !== 200 || !Array.isArray(res.data) || res.data.some(row => !row || typeof row !== 'object' || Array.isArray(row))) { failTrend(res); return; }
    trendData.value = res.data; trendResultQuery.value = { ...params };
    trendStatus.value = trendData.value.length ? 'loaded' : 'empty';
  } catch (error) { if (isCurrent()) failTrend(error); }
  finally { if (isCurrent()) trendLoading.value = false; }
}

async function loadItemNames() {
  if (focusedMode.value || medicalReadDisposed) return;
  invalidateItemNames();
  if (activeMenu.value !== 'trend' || !trendForm.patientId) return;
  const request = itemNamesRequest, owner = captureMedicalReadOwner(), patientId = trendForm.patientId;
  const controller = new AbortController(); itemNamesController = controller;
  const isCurrent = () => request === itemNamesRequest && itemNamesController === controller && !controller.signal.aborted
    && ownsMedicalRead(owner) && !focusedMode.value && patientId === trendForm.patientId;
  if (!owner.auth.token) return;
  try {
    const res = await api.getAllItemNames(patientId, { expectedAuth: owner.auth, signal: controller.signal });
    if (!isCurrent()) return;
    if (res.code !== 200 || !Array.isArray(res.data) || res.data.some(name => typeof name !== 'string')) throw new Error('INVALID_ITEM_NAMES');
    {
      const dbNames = res.data;
      const defaults = [
        '白细胞', '红细胞', '血红蛋白', '血小板', '肌酐', '尿素氮', '尿酸',
        '丙氨酸氨基转移酶', '天冬氨酸氨基转移酶', '总胆红素', '血钙', '血磷', '甲状旁腺激素',
        '铁蛋白', '转铁蛋白饱和度', '钾', '钠', '氯', '二氧化碳结合力', '白蛋白',
        '总胆固醇', '甘油三酯', '血糖', '糖化血红蛋白', 'PTH', 'β2微球蛋白', 'C反应蛋白', '铁'
      ];
      const merged = Array.from(new Set([...dbNames, ...defaults]));
      allItemNames.value = merged.sort((a, b) => a.localeCompare(b, 'zh'));
    }
  } catch {
    if (isCurrent()) { allItemNames.value = []; ElMessage.warning(reviewCopy.namesError); }
  }
}
async function loadPatientList() {
  if (focusedMode.value || medicalReadDisposed) return;
  invalidatePatientNames();
  const request = patientNamesRequest, owner = captureMedicalReadOwner();
  const isCurrent = () => request === patientNamesRequest && ownsMedicalRead(owner) && !focusedMode.value;
  if (!owner.auth.token) return;
  try {
    const res = await getPatientNames();
    if (!isCurrent()) return;
    if (res.code === 200 && Array.isArray(res.data) && res.data.every(row => row && typeof row === 'object' && !Array.isArray(row))) patientList.value = res.data;
  } catch { if (isCurrent()) patientList.value = []; }
}

function showUploadDialog() {
  resetUploadState();
  uploadDialogVisible.value = true;
}

async function handleFileChange(file, fileList) {
  if (uploadSaving.value || (fileList && !fileList.some(item => item.uid === file?.uid))) return;
  const raw = file?.raw;
  if (!raw || uploadFiles.value.some(item => item.uid === file.uid)) return;
  if (uploadFiles.value.length >= 10) {
    ElMessage.warning('最多添加 10 个报告文件');
    return;
  }
  const entry = reactive({ ...file, prepared: null });
  uploadFiles.value.push(entry);
  invalidateUploadResult();
  let prepared = raw;
  try {
    if (isImageFile(raw)) prepared = await compressImageFile(raw);
  } catch (_) { /* Keep the selected original if compression is unavailable. */ }
  // A removed file or a replaced patient draft must never be re-added by late compression.
  if (!uploadFiles.value.includes(entry)) return;
  entry.prepared = prepared;
}

function handleFileRemove(file) {
  const removed = uploadFiles.value.find(item => item.uid === file.uid);
  if (removed?.prepared) releaseUploadPreview(removed.prepared);
  uploadFiles.value = uploadFiles.value.filter(item => item.uid !== file.uid);
  invalidateUploadResult();
}

function uploadReady() {
  if (filesProcessing.value) {
    ElMessage.warning('图片仍在处理中，请稍后重试');
    return false;
  }
  if (!patientList.value.some(patient => Number(patient.id) === Number(uploadForm.patientId)) || !uploadForm.patientId) {
    ElMessage.warning('请选择有效患者');
    return false;
  }
  return true;
}

function triggerCameraUpload(target) {
  if (uploadSaving.value) return;
  const version = uploadVersion;
  const input = document.createElement('input');
  input.type = 'file';
  input.accept = 'image/*';
  input.capture = 'environment';
  input.onchange = (e) => {
    if (version !== uploadVersion || uploadSaving.value) return;
    const file = e.target.files[0];
    if (!file) return;
    const targetRef = target === 'dialog' ? uploadDialogRef : uploadRef;
    targetRef.value?.handleStart(file);
  };
  input.click();
}

function triggerAlbumUpload(target) {
  if (uploadSaving.value) return;
  const version = uploadVersion;
  const input = document.createElement('input');
  input.type = 'file';
  input.accept = 'image/*,.pdf';
  input.multiple = true;
  input.onchange = (e) => {
    if (version !== uploadVersion || uploadSaving.value) return;
    const files = Array.from(e.target.files || []);
    if (!files.length) return;
    const targetRef = target === 'dialog' ? uploadDialogRef : uploadRef;
    files.forEach(file => targetRef.value?.handleStart(file));
  };
  input.click();
}

async function startRecognize() {
  if (recognizeLoading.value || uploadSaving.value || !uploadReady()) return;
  if (!selectedFiles.value || selectedFiles.value.length === 0) {
    ElMessage.warning('请至少上传一份报告文件');
    return;
  }
  if (!uploadForm.patientId) {
    ElMessage.warning('请选择患者');
    return;
  }
  invalidateUploadResult();
  const version = uploadVersion;
  const patientId = uploadForm.patientId;
  const files = [...selectedFiles.value];
  const recordType = uploadForm.recordType;
  recognizeLoading.value = true;
  try {
    const res = await api.uploadAndRecognize(files, patientId, recordType);
    if (version !== uploadVersion) return;
    if (res.code === 200) {
      const data = res.data;
      if (data?.error) {
        ElMessage.error(data.error);
        recognizeResult.value = false;
        return;
      }
      applyOcrResultToRecords(data);
      recognizeWarning.value = data.warning || '';
      recognizeResult.value = true;
      if (data.warning) {
        ElMessage.warning(data.warning);
      }
    } else {
      ElMessage.error(res.msg || res.message || '识别失败');
    }
  } catch (e) {
    if (version !== uploadVersion) return;
    const status = e.response?.status;
    if (status === 413) {
      ElMessage.error('图片过大而被拒绝，请选择较小的文件或联系管理员。');
    } else if (e.code === 'ECONNABORTED' || e.code === 'ETIMEDOUT' || e.message?.includes('timeout')) {
      ElMessage.error('识别超时，请尝试较小的文件或在网络更稳定时重试。');
    } else {
      ElMessage.error('识别失败：' + (e.message || '未知错误'));
    }
  } finally {
    if (version === uploadVersion) recognizeLoading.value = false;
  }
}

async function buildUploadAttachments(files = [...selectedFiles.value]) {
  if (!files.length) return [];
  const attachments = [];
  for (const file of files) {
    const name = file.name?.toLowerCase() || '';
    if (name.endsWith('.pdf')) {
      attachments.push({
        fileName: file.name,
        fileType: 'PDF',
        fileSize: file.size,
        fileContent: null
      });
      continue;
    }
    const base64 = await fileToBase64(file);
    attachments.push({
      fileName: file.name,
      fileType: 'IMAGE',
      fileSize: file.size,
      fileContent: base64
    });
  }
  return attachments;
}

function mapItemsForSave(items) {
  return (items || []).map(item => ({
    itemName: item.itemName,
    resultValue: item.resultValue,
    unit: item.unit,
    referenceRange: item.referenceRange,
    isAbnormal: item.isAbnormal
  }));
}

function getFilePreviewUrl(file) {
  if (!uploadPreviewUrls.has(file)) uploadPreviewUrls.set(file, URL.createObjectURL(file));
  return uploadPreviewUrls.get(file);
}

function releaseUploadPreview(file) {
  const url = uploadPreviewUrls.get(file);
  if (url) URL.revokeObjectURL(url);
  uploadPreviewUrls.delete(file);
}

function releaseUploadPreviews() {
  for (const file of uploadPreviewUrls.keys()) releaseUploadPreview(file);
}

function addArchiveItem() {
  archiveItems.value.push({
    itemName: '',
    resultValue: '',
    unit: '',
    referenceRange: '',
    isAbnormal: 0
  });
}

function removeArchiveItem(index) {
  archiveItems.value.splice(index, 1);
}

async function saveArchiveRecord() {
  if (uploadSaving.value || !uploadReady()) return;
  if (!selectedFiles.value || selectedFiles.value.length === 0) {
    ElMessage.warning('请至少上传一份报告文件');
    return;
  }
  if (!uploadForm.patientId) {
    ElMessage.warning('请选择患者');
    return;
  }
  const version = uploadVersion;
  const files = [...selectedFiles.value];
  archiveSaving.value = true;
  try {
    const patient = patientList.value.find(p => p.id === uploadForm.patientId);
    const record = {
      patientId: uploadForm.patientId,
      patientName: patient?.patientName || '',
      recordType: uploadForm.recordType || 'IMAGE',
      recordDate: archiveForm.recordDate || localDateKey(),
      hospitalName: archiveForm.hospitalName,
      doctorName: archiveForm.doctorName,
      remark: archiveForm.remark || '',
      aiRawResult: null
    };
    const items = archiveItems.value.map(item => ({
      itemName: item.itemName,
      resultValue: item.resultValue,
      unit: item.unit,
      referenceRange: item.referenceRange,
      isAbnormal: item.isAbnormal
    }));
    const attachments = await buildUploadAttachments(files);
    if (version !== uploadVersion) return;
    const res = await api.saveRecord(record, items, attachments);
    if (version !== uploadVersion) return;
    if (res.code === 200) {
      ElMessage.success('记录保存成功');
      resetUploadState();
      uploadRef.value?.clearFiles();
      loadRecords();
    } else {
      ElMessage.error(res.message || res.msg || '保存失败');
    }
  } catch (e) {
    if (version !== uploadVersion) return;
    ElMessage.error('保存失败：' + e.message);
  } finally {
    if (version === uploadVersion) archiveSaving.value = false;
  }
}

async function saveRecognizedRecord() {
  if (uploadSaving.value || !uploadReady() || !recognizeResult.value || !recognizedRecords.value.length) return;
  const version = uploadVersion;
  const patient = patientList.value.find(item => Number(item.id) === Number(uploadForm.patientId));
  const source = { ...uploadForm, patientName: patient?.patientName || uploadForm.patientName };
  const list = recognizedRecords.value.map(record => ({ ...record, items: mapItemsForSave(record.items) }));
  const files = [...selectedFiles.value];
  recognizedSaving.value = true;
  try {
    const attachments = await buildUploadAttachments(files);
    if (version !== uploadVersion) return;

    if (list.length > 1) {
      const records = list.map(rec => ({
        patientId: source.patientId,
        patientName: source.patientName,
        recordType: rec.recordType || 'BLOOD',
        recordDate: rec.recordDate,
        hospitalName: rec.hospitalName,
        doctorName: rec.doctorName,
        remark: rec.remark || '',
        aiRawResult: JSON.stringify(rec)
      }));
      const itemsList = list.map(rec => mapItemsForSave(rec.items));
      const res = await api.saveRecordsBatch(records, itemsList, attachments);
      if (version !== uploadVersion) return;
      if (res.code === 200) {
        ElMessage.success(res.data || res.msg || '保存成功');
        uploadDialogVisible.value = false;
        resetUploadState();
        loadRecords();
      } else {
        ElMessage.error(res.message || res.msg || '保存失败');
      }
      return;
    }

    const rec = list[0];
    const record = {
      patientId: source.patientId,
      patientName: source.patientName,
      recordType: rec.recordType || source.recordType || 'BLOOD',
      recordDate: rec.recordDate,
      hospitalName: rec.hospitalName,
      doctorName: rec.doctorName,
      remark: rec.remark || '',
      aiRawResult: JSON.stringify(rec)
    };
    const items = mapItemsForSave(rec.items);
    const res = await api.saveRecord(record, items, attachments);
    if (version !== uploadVersion) return;
    if (res.code === 200) {
      ElMessage.success('保存成功');
      uploadDialogVisible.value = false;
      resetUploadState();
      loadRecords();
    } else {
      ElMessage.error(res.message || res.msg || '保存失败');
    }
  } catch (e) {
    if (version !== uploadVersion) return;
    ElMessage.error('保存失败：' + e.message);
  } finally {
    if (version === uploadVersion) recognizedSaving.value = false;
  }
}

function knownPatientName(id) {
  const patient = patientList.value.find(value => Number(value.id) === Number(id));
  return patient?.patientName || patient?.name || '';
}
function openCorrection(row) {
  if (focusedMode.value || !Number.isSafeInteger(row?.id)) return;
  clearMedicalDetail();
  correctionTarget.value = { recordId: row.id, patientId: row.patientId ?? null };
}
function openCorrectionOriginal(target) {
  correctionTarget.value = null;
  viewDetail({ id: target.recordId, patientId: target.patientId });
}
function openLegacyEditor(target) {
  correctionTarget.value = null;
  openEditDialog({ id: target.recordId, patientId: target.patientId });
}
function deleteLegacyRecord(target) {
  correctionTarget.value = null;
  deleteRecord({ id: target.recordId, patientId: target.patientId });
}
async function recoverCurrentPatient() {
  filterForm.patientId = currentPatientId.value;
  await router.replace({ path: route.path, query: { tab: 'list' } });
  await nextTick();
  if (!focusedMode.value) correctionSection.value?.focus();
}

// 筛选改变不是撤权。锁定请求或有草稿时拒绝切换，保留同一个请求 key/body。
let restoringInvalidatedFilter = false;
function changeInvalidatedFilter(enabled, previous) {
  if (restoringInvalidatedFilter) return;
  if (correctionViewState.locked || correctionViewState.dirty) {
    restoringInvalidatedFilter = true;
    filterForm.includeInvalidated = previous;
    restoringInvalidatedFilter = false;
    return;
  }
  if (!enabled) {
    records.value = records.value.filter(record => record.validity !== 'INVALIDATED');
    // 尚未返回的纯读还不知道有效性，取消其所属选择，免得旧响应重新打开已过滤记录。
    if (currentRecord.value?.validity === 'INVALIDATED' || (!currentRecord.value && detailController)) clearMedicalDetail();
    if (correctionTarget.value && (correctionViewState.validity === 'INVALIDATED' || correctionViewState.validity == null)) correctionTarget.value = null;
  }
  loadRecords();
}
watch(() => filterForm.includeInvalidated, changeInvalidatedFilter, { flush: 'sync' });

// 原始事实与详情共用患者、来源、权限和会话所有权；切换上下文立即撤销旧读取。
function clearMedicalDetail() {
  detailReadEpoch++; detailController?.abort(); detailController=null;
  currentRecord.value=null; detailDialogVisible.value=false;
}
function clearLegacyEditor() {
  editDialogVisible.value = false;
  invalidateEditDialog();
  for (const field of Object.keys(editForm)) editForm[field] = null;
  editItems.value = [];
  editAttachments.value = [];
}
function clearCorrectionContext() {
  correctionTarget.value = null;
  clearLegacyEditor();
}
function invalidateMedicalContext() { invalidateMedicalReads(); clearMedicalDetail(); clearCorrectionContext(); sourceFocus.invalidate(); }
function closeMedicalDetail(done) { clearMedicalDetail(); if (focusedMode.value) sourceFocus.invalidate(); if (typeof done === 'function') done(); }
function detailStorageChanged(event) { if (event.key == null || [...AUTH_STORAGE_KEYS, 'permissionSession', 'userMenus', 'userMenuNames', 'userRoleCodes'].includes(event.key)) invalidateMedicalContext() }
watch(detailDialogVisible, (visible, previous) => { if (!visible && previous) closeMedicalDetail() }, { flush: 'sync' });
onMounted(() => { window.addEventListener('auth-session-cleared', invalidateMedicalContext); window.addEventListener('auth-session-changed', invalidateMedicalContext); window.addEventListener('permissions-changed', invalidateMedicalContext); window.addEventListener('storage', detailStorageChanged) });
onUnmounted(() => { clearMedicalDetail(); window.removeEventListener('auth-session-cleared', invalidateMedicalContext); window.removeEventListener('auth-session-changed', invalidateMedicalContext); window.removeEventListener('permissions-changed', invalidateMedicalContext); window.removeEventListener('storage', detailStorageChanged) });
async function viewDetail(row) {
  if(focusedMode.value)return;
  clearMedicalDetail();
  const epoch=detailReadEpoch, auth={...captureAuthSession(),actorId:localStorage.getItem('userId')}, patient=currentPatientId.value, path=route.fullPath, permission=JSON.stringify(readPermissionCache());
  const owns=()=>!medicalReadDisposed&&!focusedMode.value&&epoch===detailReadEpoch&&patient===currentPatientId.value&&path===route.fullPath&&permission===JSON.stringify(readPermissionCache())&&isAuthSessionCurrent(auth)&&auth.actorId===localStorage.getItem('userId');
  detailController=new AbortController();
  try {
    const res=await api.getRecord(row.id,undefined,{includeImportFacts:true,expectedAuth:auth,signal:detailController.signal});
    if(!owns())return;
    if(res.code!==200||!validMedicalRecordBody(res.data)||String(res.data?.id)!==String(row.id)||String(res.data?.patientId??'')!==String(row.patientId??''))throw new Error('INVALID_DETAIL');
    currentRecord.value=res.data; detailDialogVisible.value=true;
  } catch { if(owns()){currentRecord.value=null;ElMessage.error('无法加载记录详情')} }
  finally { if(epoch===detailReadEpoch&&!owns())clearMedicalDetail() }
}

async function deleteRecord(row) {
  if (focusedMode.value) return;
  const auth = { ...captureAuthSession(), actorId: localStorage.getItem('userId') }, patient = currentPatientId.value, path = route.fullPath, permission = JSON.stringify(readPermissionCache());
  const owns = () => !medicalReadDisposed && !focusedMode.value && patient === currentPatientId.value && path === route.fullPath && permission === JSON.stringify(readPermissionCache()) && isAuthSessionCurrent(auth) && auth.actorId === localStorage.getItem('userId');
  try {
    await ElMessageBox.confirm('确认删除这条医疗记录吗？', '提示', { type: 'warning' });
    if (!owns()) return;
    const res = await api.deleteRecord(row.id, { expectedAuth: auth });
    if (!owns()) return;
    if (res.code === 200) {
      ElMessage.success('删除成功');
      loadRecords();
    } else {
      ElMessage.error(res.message || '删除失败');
    }
  } catch (e) {
    if (owns() && e !== 'cancel') ElMessage.error('删除失败：' + e.message);
  }
}

async function openEditDialog(row) {
  if (!row?.id || editDisposed || focusedMode.value) return;
  invalidateEditDialog();
  editAuthority = { auth: { ...captureAuthSession(), actorId: localStorage.getItem('userId') }, patient: currentPatientId.value, path: route.fullPath, permission: JSON.stringify(readPermissionCache()), controller: new AbortController() };
  const session = editSession.value, recordId = row.id;
  editDialogKey.value = session;
  Object.assign(editForm, {
    id: null, patientId: null, patientName: '', recordDate: '', recordType: 'BLOOD',
    hospitalName: '', doctorName: '', remark: ''
  });
  editItems.value = [];
  editAttachments.value = [];
  editDialogVisible.value = true;
  editLoading.value = true;
  try {
    const res = await api.getRecord(recordId, undefined, { expectedAuth: editAuthority.auth, signal: editAuthority.controller.signal });
    if (!isCurrentEdit(session)) return;
    if (res.code !== 200 || !res.data || String(res.data.id) !== String(recordId) || (res.data.patientId ?? null) !== (row.patientId ?? null)) {
      throw new Error(res.message || '无法加载医疗记录');
    }
    const fullData = res.data;
    editForm.id = fullData.id;
    editForm.patientId = fullData.patientId || null;
    editForm.patientName = fullData.patientName || '';
    editForm.recordDate = fullData.recordDate || '';
    editForm.recordType = fullData.recordType || 'BLOOD';
    editForm.hospitalName = fullData.hospitalName || '';
    editForm.doctorName = fullData.doctorName || '';
    editForm.remark = fullData.remark || '';
    editItems.value = (fullData.items || []).map(item => ({
      id: item.id,
      itemName: item.itemName,
      resultValue: item.resultValue,
      unit: item.unit,
      referenceRange: item.referenceRange,
      isAbnormal: item.isAbnormal
    }));
    editAttachments.value = (fullData.attachments || []).map(att => ({
      id: att.id,
      fileName: att.fileName,
      fileType: att.fileType,
      fileSize: att.fileSize,
      fileContent: att.fileContent
    }));
    editReady.value = true;
  } catch (e) {
    if (!isCurrentEdit(session)) return;
    const status = Number(e?.response?.status || e?.code);
    if (status === 401 || status === 403) {
      clearLegacyEditor();
      ElMessage.error("访问权限已变化，当前编辑内容已清空。请重新检查访问权限。");
    } else ElMessage.error('表单数据加载失败：' + e.message);
  } finally {
    if (isCurrentEdit(session)) editLoading.value = false;
  }
}

function addEditItem() {
  if (editLocked.value || !isCurrentEdit(editSession.value)) return;
  editItems.value.push({
    itemName: '',
    resultValue: '',
    unit: '',
    referenceRange: '',
    isAbnormal: 0
  });
}

function removeEditItem(index) {
  if (editLocked.value || !isCurrentEdit(editSession.value)) return;
  editItems.value.splice(index, 1);
}

async function saveEditRecord() {
  const session = editSession.value;
  if (!isCurrentEdit(session) || editLocked.value || editFilesProcessing.value) return;
  const request = ++editSaveRequest;
  const isCurrentSave = () => isCurrentEdit(session) && request === editSaveRequest;
  editSaving.value = true;
  try {
    const record = {
      id: editForm.id,
      patientId: editForm.patientId,
      patientName: editForm.patientName,
      recordType: editForm.recordType,
      recordDate: editForm.recordDate,
      hospitalName: editForm.hospitalName,
      doctorName: editForm.doctorName,
      remark: editForm.remark
    };
    const items = editItems.value.map(item => ({
      id: item.id,
      itemName: item.itemName,
      resultValue: item.resultValue,
      unit: item.unit,
      referenceRange: item.referenceRange,
      isAbnormal: item.isAbnormal
    }));
    // Edittimekeepcurrenthas Attachment (from  editAttachments get, keep id toconvenientafter endrangepointalready has  and newUpload )
    const attachments = editAttachments.value?.length > 0
      ? editAttachments.value.map(att => ({
          id: att.id,
          fileName: att.fileName,
          fileType: att.fileType || 'IMAGE',
          fileSize: att.fileSize,
          fileContent: att.fileContent
        }))
      : [];
    const res = await api.updateRecord(record, items, attachments, { expectedAuth: editAuthority.auth, signal: editAuthority.controller.signal });
    if (!isCurrentSave()) return;
    if (res.code === 200) {
      ElMessage.success('保存成功');
      editDialogVisible.value = false;
      loadRecords();
    } else {
      ElMessage.error(res.message || '保存失败');
    }
  } catch (e) {
    if (!isCurrentSave()) return;
    const status = Number(e?.response?.status || e?.code);
    if (status === 401 || status === 403) {
      clearLegacyEditor();
      ElMessage.error("访问权限已变化，当前编辑内容已清空。请重新检查访问权限。");
    } else ElMessage.error('保存失败：' + e.message);
  } finally {
    if (isCurrentSave()) editSaving.value = false;
  }
}

function handlePaste(e) {
  if (uploadSaving.value) return;
  const isUploadPage = activeMenu.value === 'upload';
  const isUploadDialog = uploadDialogVisible.value;
  if (!isUploadPage && !isUploadDialog) return;
  const items = e.clipboardData?.items;
  if (!items) return;
  let added = 0;
  const targetRef = isUploadDialog ? uploadDialogRef : uploadRef;
  for (let i = 0; i < items.length; i++) {
    const item = items[i];
    if (item.type.indexOf('image') === -1) continue;
    const file = item.getAsFile();
    if (!file) continue;
    if (selectedFiles.value.length + added >= 5) {
      ElMessage.warning('最多可粘贴 5 张图片');
      break;
    }
    targetRef.value?.handleStart(file);
    added++;
  }
  if (added > 0) {
    ElMessage.success(`已粘贴 ${added} 张图片`);
  }
}

onMounted(() => {
  window.addEventListener('paste', handlePaste);
  loadPatientList();
  if (['list', 'abnormal'].includes(activeMenu.value)) loadRecords();
});

onUnmounted(() => {
  window.removeEventListener('paste', handlePaste);
  invalidateUploadResult();
  releaseUploadPreviews();
  uploadFiles.value = [];
});

// switchPatientafter againloadExaminationitemlist
watch(() => uploadForm.patientId, (patientId, previousId) => {
  if (!resettingUpload && patientId !== previousId) resetUploadState(patientId);
}, { flush: 'sync' });
watch(uploadDialogVisible, (visible, previous) => {
  if (!visible && previous) resetUploadState();
}, { flush: 'sync' });
watch(currentPatientId, (newVal, oldVal) => {
  if (newVal !== oldVal) {
    uploadDialogVisible.value = false;
    resetUploadState(newVal);
    // 顶栏首次异步选中和以后切换患者都同步到趋势表单，保留页内单独切换患者的能力。
    trendForm.patientId = newVal;
    loadPatientList();
  }
}, { flush: 'sync' });
watch([currentPatientId, () => trendForm.patientId, () => route.fullPath], loadItemNames, { immediate: true });
</script>

<style scoped src="@/styles/module-layout.css"></style>
<style scoped>
.current-review-summary, .current-review-notice { overflow-wrap: anywhere; white-space: normal; }
.current-review-summary p { margin: 6px 0; }
.current-review-summary :deep(.el-tag) { height: auto; white-space: normal; line-height: 1.5; }
.current-review-notice { color: var(--ink-600); }
.source-reported-flag { display: block; margin-top: 6px; color: var(--ink-600); }


.record-heading .left {
  flex: 1;
}

.record-heading .left > div {
  min-width: 0;
  overflow-wrap: anywhere;
}

.record-heading-art {
  display: block;
  flex: 0 0 160px;
  width: 160px;
  height: auto;
  border-radius: 12px;
}

@media (max-width: 768px) {


  .record-heading-art {
    flex-basis: 96px;
    width: 96px;
  }
}

@media (max-width: 375px) {
  .record-heading-art {
    flex-basis: 80px;
    width: 80px;
  }
}

.upload-text {
  margin-top: 8px;
  color: var(--ink-500);
}

.upload-text em {
  color: var(--care-700);
  font-style: normal;
  font-weight: 600;
}

.recognize-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 32px;
  color: var(--care-700);
  font-size: 14px;
}

.recognize-result {
  margin-top: 16px;
  max-height: 500px;
  overflow-y: auto;
  padding-right: 4px;
}

.recognize-items-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.recognize-items-count {
  font-size: 13px;
  color: var(--ink-500);
}

.recognize-items-actions {
  display: flex;
  gap: 8px;
}

.recognize-items-table :deep(.el-input__wrapper) {
  box-shadow: none;
}

.upload-panel .upload-drop {
  max-width: 480px;
}

.mobile-upload-actions {
  display: flex;
  gap: 10px;
  margin-top: 10px;
  flex-wrap: wrap;
}



.stats-empty {
  padding: 24px 0;
  animation: panel-enter 0.35s cubic-bezier(0.25, 0.46, 0.45, 0.94) both;
}

.trend-chart-wrap {
  background: var(--paper);
  border-radius: 12px;
  border: 1px solid var(--line);
  padding: 16px;
  margin-bottom: 16px;
}

.trend-chart {
  width: 100%;
  height: 360px;
}

/* Attachmentimagestyle */
.attachment-images {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  padding: 12px 0;
}

.attachment-image-wrapper {
  position: relative;
  width: 150px;
  height: 150px;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid var(--line);
}

.attachment-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
  cursor: pointer;
}

.attachment-delete-btn {
  position: absolute;
  top: 6px;
  right: 6px;
  width: 24px;
  height: 24px;
  padding: 0;
  font-size: 14px;
  background: rgba(0, 0, 0, 0.6);
  border: none;
  color: var(--on-accent);
  opacity: 0;
  transition: opacity 0.2s;
}

.attachment-image-wrapper:hover .attachment-delete-btn {
  opacity: 1;
}

.edit-attachment-upload {
  margin-bottom: 8px;
}

.archive-preview {
  margin-top: 8px;
}

.archive-preview .attachment-image-wrapper {
  display: flex;
  flex-direction: column;
  height: auto;
  width: 150px;
}

.archive-preview .attachment-image {
  height: 150px;
}

.detail-other-attachments {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.detail-pdf-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--ink-700);
  padding: 8px 12px;
  background: var(--surface-subtle);
  border-radius: 8px;
}
.attachment-file-name {
  font-size: 12px;
  color: var(--ink-500);
  padding: 4px 6px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  text-align: center;
  background: var(--surface-subtle);
}


/* Detail results: retain the desktop table and show complete labelled values on phones. */
.medical-result-cards {
  display: none;
  gap: 12px;
  min-width: 0;
}
.medical-result-card {
  min-width: 0;
  padding: 14px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
  overflow-wrap: anywhere;
}
.medical-result-card h3 { margin: 0 0 12px; font-size: 15px; line-height: 1.5; }
.medical-result-card dl { display: grid; gap: 10px; margin: 0; }
.medical-result-card dl > div { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.4fr); gap: 12px; align-items: start; }
.medical-result-card dt { color: var(--ink-500); font-size: 12px; line-height: 1.5; }
.medical-result-card dd { min-width: 0; margin: 0; color: var(--ink-800); font-size: 14px; line-height: 1.5; }
.medical-result-status { display: inline-block; padding: 2px 8px; border-radius: 6px; background: var(--surface-subtle); }
.medical-result-status--success { color: var(--success); background: var(--success-soft); }
.medical-result-status--warning { color: var(--warning); background: var(--warning-soft); }
.medical-result-status--danger { color: var(--danger); background: var(--danger-soft); }

.medical-result-empty { margin: 0; padding: 16px; color: var(--ink-500); }
@media (max-width: 600px) {
  .medical-result-table { display: none; }
  .medical-result-cards { display: grid; }
}
</style>

<style scoped>.focused-source{padding:24px;min-width:0;overflow-wrap:anywhere}.focused-source button{min-height:44px;padding:10px 16px;margin:8px;font:inherit}.focused-source button:focus-visible{outline:3px solid var(--care-600)}</style>

<style scoped src="@/styles/control-row-toolbar.css"></style>

<style scoped>
.medical-record-management-entry { min-height: 44px; max-width: 100%; padding: 8px 10px; font: inherit; white-space: normal; overflow-wrap: anywhere; }
.medical-record-management-entry:focus-visible { outline: 3px solid var(--care-600); outline-offset: 2px; }
:global(body.care-senior) .medical-record-management-entry { min-height: 48px; }
</style>

<style scoped>
.trend-status-tag {
  max-width: 100%;
  height: auto;
  white-space: normal;
  overflow-wrap: anywhere;
  word-break: normal;
  line-height: 1.5;
}

.trend-status-tag :deep(.el-tag__content) {
  min-width: 0;
}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.record-heading-art { width: 108px; flex-basis: 108px; border-radius: 14px; }
.upload-panel { max-width: 1080px; margin-inline: auto; }
.upload-text { font-size: 14px; line-height: 1.8; }
.recognize-result { margin-top: 28px; }
.focused-source { width: 100%; max-width: 1080px; margin-inline: auto; }
.submission-patient { padding: 12px 16px; border-radius: 10px; background: var(--care-50); font-size: 14px; line-height: 1.7; }
@media (max-width: 640px) { .record-heading-art { width: 88px; flex-basis: 88px; } .upload-form :deep(.el-form-item__label) { white-space: normal; line-height: 1.5; } }
</style>

<style scoped>
@media (max-width: 600px) { .medical-record-manager :deep(.workspace-page-heading__actions) { display: none; } }
</style>
