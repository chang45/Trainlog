// 同步真实建表 SQL 数据字典与说明书中的 Mermaid 图源，不生成虚构证据。
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const dir = path.join(root, '大作业', '01-架构设计文档')
const docPath = path.join(dir, '架构设计说明书.md')
const sql = fs.readFileSync(path.join(root,'backend1','TrainLog','sql','00-schema.sql'),'utf8')
const tables = [...sql.matchAll(/CREATE TABLE\s+`?(\w+)`?\s*\(([\s\S]*?)\) ENGINE=/gi)]
const meaning = {id:'主键标识', user_id:'数据所属用户', task_id:'任务业务标识', role:'角色或消息身份', status:'业务状态', created_at:'创建时间', updated_at:'更新时间', name:'名称', content:'正文内容', source:'来源', type:'业务类型', enabled:'启用标记', program_id:'所属训练计划', program_item_id:'所属计划项', coach_id:'教练用户标识', student_id:'学员用户标识', coach_relation_id:'教练绑定关系', created_by:'创建人', active_student_id:'仅有效绑定生成的学员键', expires_at:'失效时间', ended_at:'解绑时间', diet_access:'是否授权饮食数据', body_metrics_access:'是否授权体测数据', week_start:'所在周的周一', scheduled_date:'计划执行日期', target_duration:'目标时长（分钟）', target_distance:'目标距离（千米）', task_id:'任务标识', record_id:'关联训练或饮食记录', completed_at:'完成时间', recognition_task_id:'识别任务幂等键', delivery_id:'本轮投递标识', attempt_count:'自动尝试次数', manual_retries:'人工重试次数', next_run_at:'下次执行/租约截止时间', dlq_received_at:'死信接收时间', eaten_date:'饮食日期', error_message:'失败原因', part_no:'图片分段编号', source_part:'图片输入分段', calories:'热量估算值', protein:'蛋白质克数', carbs:'碳水克数', fat:'脂肪克数', username:'登录名', password_hash:'不可逆密码哈希', nickname:'用户昵称', avatar_url:'头像对象地址', note:'备注', category:'业务大类', sort_order:'展示排序', description:'说明文字', tips:'注意事项', goal:'训练目标', weight_kg:'重量（千克）', height_cm:'身高（厘米）', gender:'性别', age:'年龄', method:'请求方法', uri:'请求路径', cost_ms:'耗时（毫秒）'}
let dict='### 5.2 D2 数据字典（与全量建表脚本同步）\n\n以下列出全部 '+tables.length+' 张当前业务表。类型保留 SQL 长度及精度，默认值仅记录实际 DDL；`—` 表示未显式声明。PK/UK/FK 等表级约束在每张表后逐一列出。\n\n'
for (let i=0;i<tables.length;i++) {
 const [,name,body]=tables[i]
 const lines=body.split(/\r?\n/).map(x=>x.trim()).filter(x=>x && !x.startsWith('--'))
 const fields=[],keys=[]
 for(const line of lines){
  if(/^(?:PRIMARY KEY|UNIQUE KEY|KEY |CONSTRAINT |FOREIGN KEY)/i.test(line)){keys.push(line.replace(/,$/,''));continue}
  const m=line.match(/^`?(\w+)`?\s+([a-z]+(?:\([^)]*\))?)(.*)$/i);if(!m)continue
  const [,field,type,rest]=m,tail=rest.replace(/,$/,'');const comment=tail.match(/COMMENT\s+'([^']*)'/i)?.[1]
  const def=tail.match(/\bDEFAULT\s+('(?:[^']|'')*'|b'[^']*'|CURRENT_TIMESTAMP(?:\(\d+\))?|[^\s,]+)/i)?.[1]??'—'
  const c=[/NOT NULL/i.test(tail)?'NOT NULL':'可空',/AUTO_INCREMENT/i.test(tail)?'自增':'',/GENERATED ALWAYS/i.test(tail)?'生成列':'',/PRIMARY KEY/i.test(tail)?'PK':''].filter(Boolean).join('；')
  fields.push(`| ${field} | ${type} | ${c} | ${def} | ${comment||meaning[field]||field.replaceAll('_',' ')} |`)
 }
 dict+=`#### 5.2.${i+1} ${name}\n\n| 字段 | 类型（含长度/精度） | 约束 | 默认 | 业务含义 |\n| --- | --- | --- | --- | --- |\n${fields.join('\n')}\n\n表级约束与索引：${keys.length?keys.map(k=>'`'+k.replaceAll('`','')+'`').join('；'):'无独立表级约束（见字段内联声明）'}。\n\n`
}
let doc=fs.readFileSync(docPath,'utf8').replace(/### 5\.2 D2[\s\S]*?(?=### 5\.3 D3)/,dict)
fs.writeFileSync(docPath,doc,'utf8')
const imageDir=path.join(dir,'images');const figs=[...doc.matchAll(/```mermaid\r?\n([\s\S]*?)\r?\n```/g)]
let readme='# 架构图可编辑源\n\n由 `scripts/sync-architecture.mjs` 从说明书提取。图序与正文出现顺序一致。\n\n'
const names=new Set()
for(let i=0;i<figs.length;i++){
 const fig=figs[i][1],kind=fig.trim().split(/\s/)[0],name=`fig-${String(i+1).padStart(2,'0')}-${({flowchart:'flow',sequenceDiagram:'seq',classDiagram:'class',erDiagram:'er','stateDiagram-v2':'state'})[kind]||'diagram'}.mmd`
 names.add(name);fs.writeFileSync(path.join(imageDir,name),fig+'\n');readme+=`- ${name}：${kind}\n`
}
for(const name of fs.readdirSync(imageDir)) if(/^fig-\d+-\w+\.mmd$/.test(name)&&!names.has(name))fs.unlinkSync(path.join(imageDir,name))
fs.writeFileSync(path.join(imageDir,'README.md'),readme)
console.log(`Synced ${tables.length} tables, ${figs.length} editable diagrams`)
