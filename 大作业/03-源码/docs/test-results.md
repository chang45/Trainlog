# 实际测试结果（2026-12-18）

本机隔离 MySQL、真实 Redis、RabbitMQ、Tomcat HTTP/WebSocket；测试使用模拟 AI；不调用外部模型。

## org.examplexxx.trainlog.BusinessConcurrencyIntegrationTests
tests=8 failures=0 errors=0 skipped=0

- successfulLoginCounterIsAtomicAcrossConnections — PASS
- staleProfileUpdateRejectedAndNutritionWriteFailureRollsBack — PASS
- concurrentCoachInvitationsAcceptanceAndEndVsTaskCreation — PASS
- concurrentRecognitionRetriesShareTaskAndRespectPendingQuota — PASS
- reciprocalRequestsAndAcceptRejectOnlyCreateOneRelation — PASS
- chatReplayIsPersistedOnceAndReadCursorDoesNotConsumeNewerMessages — PASS
- onePendingAssistantTaskTimeoutAndQueueRejection — PASS
- concurrentCreationRespectsLimitAndSingleActiveAndStaleEdit — PASS

## org.examplexxx.trainlog.CoachAccessTests
tests=11 failures=0 errors=0 skipped=0

- revokedRoleCannotReadPreviouslyBoundStudent — PASS
- coachRoleAloneCannotReadStudent — PASS
- rejectsAttemptToChangeCompletedTask — PASS
- rejectsEmptyWeeklyPlan — PASS
- anotherStudentsTaskCannotBeCompleted — PASS
- publishesAllRowsForCurrentWeekByDefault — PASS
- editsStudentTemplateAndOnlySynchronizesPendingCurrentAndFutureTasks — PASS
- coachCannotEditProgramOutsideStudentOwnership — PASS
- updatesPendingCoachRowsWithoutChangingCompletedRows — PASS
- alreadyCompletedTaskCannotConsumeAnotherRecord — PASS
- rejectsWholePlanBeforeWritingIfAnyDateIsOutsideWeek — PASS

## org.examplexxx.trainlog.CoachMapperIntegrationTests
tests=3 failures=0 errors=0 skipped=0

- coachEditsBothProgramSourcesWithoutDeletingCompletedTasks — PASS
- invitationWorkoutReviewAndRevocation — PASS
- queriesEmptyCoachAndStudentSafely — PASS

## org.examplexxx.trainlog.config.RabbitMqConverterTests
tests=1 failures=0 errors=0 skipped=0

- recognitionMessageSurvivesJsonRoundTrip — PASS

## org.examplexxx.trainlog.DietRecognitionIntegrationTests
tests=7 failures=0 errors=0 skipped=0

- attemptsStopAndOnlyAdminCanReplayOnce — PASS
- activeLeasePreventsTimeoutAndStaleDeliveryCannotRenew — PASS
- concurrentRedeliveryClaimsOnceAndUniqueIndexGuardsWrites — PASS
- rollbackBetweenWritesAndRetrySameTask — PASS
- expiredWorkerAndOldPublishCallbacksCannotOverwriteNewOwner — PASS
- brokerRejectsIntoExclusiveDeadLetterQueue — PASS
- databaseRecoversUnpublishedTaskAndBoundedQueueTimeout — PASS

## org.examplexxx.trainlog.LiveConcurrencySmokeTests
tests=1 failures=0 errors=0 skipped=0

- actualHttpAndMultiDeviceWebSocketReplayRecovery — PASS

## org.examplexxx.trainlog.mq.DietRecognitionLeaseManagerTests
tests=2 failures=0 errors=0 skipped=0

- retriesHeartbeatAfterTransientDatabaseFailure — PASS
- renewsOnlyWhileCurrentDeliveryOwnsAnUnexpiredTask — PASS

## org.examplexxx.trainlog.PhaseTwoConcurrencyTests
tests=4 failures=0 errors=0 skipped=0

- slowConnectionIsClosedWithoutBlockingOtherConnections — PASS
- realRedisLeaseAndIdempotencyAndAccountLock — PASS
- logOverloadAndWriteFailureAreCounted — PASS
- multipleDevicesReceiveAndEachConnectionSerializesSends — PASS

## org.examplexxx.trainlog.TrainingExerciseMediaTests
tests=4 failures=0 errors=0 skipped=0

- failedUploadNeverReturnsAnAddress — PASS
- keepsStableEditAddressesAndSignsBothAngles — PASS
- doesNotSignOtherResourcesOrRewriteThirdPartyLinks — PASS
- rejectsLocalPathsAndStripsSignatureBeforeSaving — PASS

## org.examplexxx.trainlog.TrainLogApplicationTests
tests=1 failures=0 errors=0 skipped=0

- contextLoads — PASS

后端 42/42 通过（失败 0，错误 0，跳过 0）；前端 3/3，Vite 生产构建成功。
第二阶段新增 8 项真实数据库/Redis及模拟 WebSocket、日志队列和实际 HTTP/WebSocket 联调回归。未实施跨实例公网压测与真实浏览器多端通信测试。
