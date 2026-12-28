import fs from 'node:fs/promises';
import path from 'node:path';
import { createRequire } from 'node:module';
import { pathToFileURL } from 'node:url';

const modules=process.env.CODEX_RUNTIME_NODE ?? path.join(process.env.USERPROFILE,'.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules');
const require=createRequire(path.join(modules,'__entry__.js'));
const {Presentation,PresentationFile}=await import(pathToFileURL(require.resolve('@oai/artifact-tool')).href);
const sharp=require('sharp');
const out='大作业/04-演示', evidence=path.join(out,'screenshots'), diagrams='大作业/01-架构设计文档/images';
const work='.tools/course-build/defense';await fs.mkdir(work,{recursive:true});
const pres=Presentation.create({slideSize:{width:1280,height:720}});
const C={navy:'#112b42',text:'#17334c',teal:'#137d7b',bg:'#F4F7F9',muted:'#506577',line:'#B8CBD7',white:'#FFFFFF',blue:'#DCEAF5',mint:'#E0F1ED',red:'#9A332A'};
const font='Microsoft YaHei';
function box(s,x,y,w,h,fill=C.white){return s.shapes.add({geometry:'rect',position:{left:x,top:y,width:w,height:h},fill,line:{fill:'none'}})}
function tx(s,t,x,y,w,h,size=22,color=C.text,bold=false){let a=s.shapes.add({name:t.slice(0,28),geometry:'textbox',position:{left:x,top:y,width:w,height:h}});a.text=t;a.text.style={fontFamily:font,fontSize:size,color,bold,verticalAlignment:'middle'};return a;}
async function pic(s,f,x,y,w,h){let b=await fs.readFile(f);if(f.endsWith('.svg'))b=await sharp(b,{density:160}).png().toBuffer();return s.images.add({blob:b,contentType:'image/png',alt:path.basename(f),fit:'contain',position:{left:x,top:y,width:w,height:h}});}
function page(title,sub){let s=pres.slides.add();s.background.fill=C.bg;box(s,0,0,1280,9,C.teal);tx(s,title,58,39,1170,63,39,C.navy,true);tx(s,sub,60,107,1150,44,20,C.muted);box(s,60,656,1160,2,C.line);tx(s,'TrainLog  ｜  软件体系架构  ·  刘文杰  s26051403  ｜  2026-12-17',60,668,1050,26,15,C.muted);tx(s,String(pres.slides.items.length).padStart(2,'0'),1177,668,45,26,15,C.muted);return s;}
function card(s,x,y,w,h,title,body,fill=C.white){box(s,x,y,w,h,fill);box(s,x,y,6,h,C.teal);tx(s,title,x+22,y+14,w-42,42,25,C.navy,true);tx(s,body,x+22,y+66,w-42,h-76,20,C.text);}
function block(s,x,y,w,h,title,body,fill=C.blue){box(s,x,y,w,h,fill);tx(s,title,x+16,y+10,w-30,38,25,C.navy,true);tx(s,body,x+16,y+53,w-30,h-57,18,C.text);}
let s=pres.slides.add();s.background.fill=C.navy;box(s,0,0,1280,12,C.teal);tx(s,'软件体系架构 · 课程答辩',58,52,630,52,25,'#86D9CF',true);tx(s,'TrainLog',56,132,620,100,70,C.white,true);tx(s,'健身记录与\n教练协作平台',60,245,560,158,42,C.white,true);tx(s,'刘文杰  ｜  s26051403\n个人项目  ·  2026 年 12 月 17 日',60,525,550,100,23,'#C9DDE7');await pic(s,path.join(evidence,'02-训练首页.png'),650,125,580,435);
s=page('把训练、饮食与教练协作连成闭环','目标：结构化记录、可追溯计划、按角色授权和可靠的异步任务。');
card(s,60,175,370,405,'USER · 训练者','记录训练与饮食\n制定周计划、统计与成就\n动作库、助手、好友聊天\n接收邀请并控制授权',C.white);card(s,455,175,370,405,'COACH · 教练','主动邀请学员\n查看授权范围内信息\n创建、调整学员本周计划\n关注任务完成情况',C.mint);card(s,850,175,370,405,'ADMIN · 管理员','用户状态维护与授予角色\n维护动作库\n记录操作与管理失败识别\n按版本校验执行人工重试',C.white);
s=page('五视图由同一业务需求驱动','11 个业务模块 + 2 个支撑模块；每个关键场景对应实现、数据和运行证据。');
block(s,195,171,450,90,'需求与质量约束','角色、场景、非功能目标',C.mint);tx(s,'↓',390,265,50,37,27,C.teal,true);block(s,195,305,450,92,'逻辑视图','功能模块与协作边界');block(s,60,428,215,95,'数据视图','实体与一致性');block(s,310,428,215,95,'开发视图','依赖与构建');block(s,560,428,215,95,'运行视图','进程与并发');tx(s,'↙',128,398,40,29,20,C.teal,true);tx(s,'↓',398,398,40,29,20,C.teal,true);tx(s,'↘',648,398,40,29,20,C.teal,true);tx(s,'↘',128,522,40,29,20,C.teal,true);tx(s,'↓',398,522,40,29,20,C.teal,true);tx(s,'↙',648,522,40,29,20,C.teal,true);block(s,195,555,450,84,'物理视图','部署拓扑与安全域',C.mint);card(s,795,172,425,142,'逻辑 / 数据','功能边界、对象关系、17张表');card(s,795,330,425,142,'开发 / 运行','分层代码、接口、状态机与线程');card(s,795,488,425,142,'物理 / ADR','部署拓扑、边界、11项决策');
s=page('逻辑视图：前后端分离，服务端模块化单体','Vue 3 / Vite → Spring Boot 4 → MyBatis / MySQL；异步识别由 RabbitMQ 解耦。');
await pic(s,path.join(diagrams,'fig-05-flow.svg'),60,164,720,460);card(s,810,182,410,195,'同步业务','REST 接口负责记录、计划及权限；WebSocket 支撑聊天。',C.white);card(s,810,396,410,195,'异步业务','图片识别任务通过消息队列与消费端处理；AI 调用失败不阻塞主要页面。',C.mint);
s=page('数据视图：17 张表支撑角色、记录与一致性','以用户为归属根；任务、记录和计划通过唯一键与事务保护数据。');
block(s,60,187,342,148,'用户与协作','sys_user\ncoach_invitation / relation');block(s,469,187,342,148,'训练闭环','training_program / item\nweekly_task / completion');block(s,878,187,342,148,'饮食识别','diet_recognition_task / input\ndiet_record');
box(s,60,365,1160,244,C.white);tx(s,'关键数据库约束',83,380,1100,48,27,C.teal,true);tx(s,'识别任务号唯一：同一任务最多生成一条饮食记录\n周任务完成记录唯一：同一训练记录不能重复计入完成任务\n教练关系活跃学员唯一：绑定与解绑受状态和权限约束',83,441,1095,145,25,C.navy);
s=page('开发视图：层依赖明确，API 与 SQL 可追踪','构造器注入、Result<T>、BizException、MyBatis XML；前端以 API 模块组织请求。');
const layers=[['Controller / Interceptor','参数、JWT 与角色'],['Service / Impl','业务规则、事务'],['Mapper + XML','参数绑定、聚合 SQL'],['MySQL','约束、索引、持久化']];layers.forEach(([a,b],i)=>block(s,60+i*298,190,252,145,a,b,i%2?C.mint:C.blue));for(let i=0;i<3;i++)tx(s,'→',315+i*298,235,43,40,24,C.teal,true);
card(s,60,384,552,210,'工程质量','17 个 Controller；实际 OpenAPI 71 路径 / 83 操作。\n19 项后端指定测试、3 项前端测试通过。');card(s,642,384,578,210,'五个 AI Skill','项目脚手架 · 模块生成 · 架构同步\n测试质量门禁 · 部署脚本；历史记录待核实。');
s=page('运行视图：饮食图片识别的五状态与重试','数据库维护状态与有效投递号；消费者仅处理成功抢占的有效租约。');
for(const [i,[state,desc]] of [['PENDING','提交任务与输入'],['QUEUED','预留投递号'],['PROCESSING','条件抢占租约'],['SUCCESS','事务完成']].entries()){block(s,60,169+i*115,395,85,state,desc,i===3?C.mint:C.blue);if(i<3)tx(s,'↓',236,254+i*115,40,29,23,C.teal,true);}block(s,490,388,248,103,'FAILED','达到重试上限', '#F7E3E0');tx(s,'→',455,414,40,36,21,C.red,true);tx(s,'异常或超时 → 退避重试；人工重试重新进入 PENDING',490,505,245,113,18,C.muted);card(s,765,177,455,180,'正常流转','PENDING → QUEUED → PROCESSING → SUCCESS。');card(s,765,378,455,226,'失败与恢复','发送失败或租约超时：退避后重试；达到上限进入 FAILED。管理员人工重试有状态版本保护。',C.mint);
s=page('三个关键 ADR：权限、消息、事务','设计不是简单堆技术；每个决策都与风险、约束和实际验证相对应。');
card(s,60,187,370,416,'权限与授权','ADR-005 / 011\nJWT 身份 + DB 角色 + 绑定授权\n避免前端角色守卫成为唯一防线\n普通用户访问管理员 API：403');card(s,455,187,370,416,'异步消息','ADR-006\n先保存任务，发布后确认\n投递标识、租约、恢复与有限重试\n避免消费或发布故障造成重复处理',C.mint);card(s,850,187,370,416,'一致性与幂等','ADR-003 / 006\n唯一任务号与事务内更新\n模拟写记录后异常并回滚\n旧消费者不能覆盖新租约');
s=page('物理视图：本机真实联调，容器化为部署方案','当前已访问前端 5173 / API 8080；MySQL、Redis、RabbitMQ 端口可达。');
await pic(s,path.join(diagrams,'fig-20-flow.svg'),58,159,705,475);card(s,793,180,427,200,'现状','本地开发机实测；独立库初始化与恢复验证，不涉及现有业务数据。');card(s,793,402,427,200,'目标部署','Compose + Nginx；生产 HTTPS、内网数据层、备份及监控。云端或校园网地址待提供。',C.mint);
s=page('真实本机运行截图：用户、管理员与教练','演示账号隔离；管理员筛选至演示用户，角色验证结束后恢复 USER。');
for(const [i,f] of ['02-训练首页.png','13-管理员演示账号筛选.png','14-教练工作台.png'].entries()){await pic(s,path.join(evidence,f),60+i*391,191,370,300);tx(s,['训练者首页（有演示记录）','管理员只筛选演示账号','教练入口及工作台'][i],60+i*391,496,370,60,20,C.navy,true);}
s=page('测试：验证并发、事务与统计接口','数据仅来自 2026-12-17 本机验证，不代表生产 SLA；不以短时样本替代容量测试。');
for(const [i,[v,l]] of [['150','统计接口请求 / 10并发'],['0','接口失败'],['59.9 ms','第二轮 P95 延迟']].entries()){box(s,60+i*391,182,370,170,i===1?C.mint:C.white);tx(s,v,80+i*391,198,330,75,49,C.teal,true);tx(s,l,80+i*391,285,330,48,19,C.muted);}
card(s,60,378,550,224,'数据库与消息测试','17 表、42 动作空库初始化；7 项识别集成测试全部通过，含竞争、回滚、重试、超时和真实死信验证；3 项教练集成测试通过。');card(s,640,378,580,224,'结果边界','后端 29 项、前端 3 项通过；隔离库备份恢复核验。远程 CI、覆盖率及生产压力测试待验证。');
s=page('交付可审计，尚未验证的事项明确披露','正式报告、可编辑图源、ADR、Skill、源码与接口文档同步交付。');
card(s,60,190,550,398,'已交付证据','56 页架构 PDF；21 张架构图及可编辑源\n11 项 ADR；13 条五视图追溯\n14 张本机截图；OpenAPI 71 路径、83 操作\n5 个 Skill；脚本验证与质量门禁记录',C.mint);card(s,640,190,580,398,'提交前本人完成','提供实际在线部署地址与演示账号\n录制本人讲解、功能演示及 IDE 走查\n核实 AI 使用占比、教师确认和历史记录\nGit 提交与周数不足：继续真实开发');

await (await PresentationFile.exportPptx(pres)).save(path.join(out,'答辩PPT.pptx'));
for(let i=0;i<pres.slides.items.length;i++){const png=await pres.export({slide:pres.slides.items[i],format:'png',scale:1});await fs.writeFile(path.join(work,`slide-${String(i+1).padStart(2,'0')}.png`),new Uint8Array(await png.arrayBuffer()));console.log('Rendered',i+1);}





