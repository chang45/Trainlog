package org.examplexxx.trainlog;

import com.aliyun.oss.OSS;
import com.aliyun.oss.model.ObjectMetadata;
import org.examplexxx.trainlog.constant.TrainingExerciseVideoConstant;
import org.examplexxx.trainlog.entity.TrainingExercise;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.TrainingExerciseMapper;
import org.examplexxx.trainlog.properties.AliOssProperties;
import org.examplexxx.trainlog.service.impl.TrainingExerciseServiceImpl;
import org.examplexxx.trainlog.utils.TrainingExerciseMediaUtil;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.InputStream;
import java.net.URI;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TrainingExerciseMediaTests {
    private static final String BUCKET = "test-media";
    private static final String ENDPOINT = "oss-cn-beijing.aliyuncs.com";
    private static final String ROOT = "https://" + BUCKET + "." + ENDPOINT + "/";
    private static final String DIR = ROOT + TrainingExerciseVideoConstant.LIBRARY;
    private final OSS client = mock(OSS.class);
    private final TrainingExerciseMediaUtil media;

    TrainingExerciseMediaTests() {
        AliOssProperties properties = new AliOssProperties();
        properties.setBucketName(BUCKET);
        properties.setEndpoint(ENDPOINT);
        media = new TrainingExerciseMediaUtil(client, properties);
    }

    @Test
    void keepsStableEditAddressesAndSignsBothAngles() {
        when(client.generatePresignedUrl(eq(BUCKET), anyString(), any(Date.class)))
                .thenAnswer(call -> URI.create(ROOT + call.getArgument(1) + "?signed=1").toURL());
        TrainingExercise exercise = new TrainingExercise();
        exercise.setVideoUrl(DIR + "squat.mp4");
        exercise.setCoverUrl(DIR + "squat.jpg");
        var result = media.present(exercise);
        assertEquals(exercise.getVideoUrl(), result.getVideoUrl());
        assertEquals(exercise.getCoverUrl(), result.getCoverUrl());
        assertEquals(DIR + "squat.mp4?signed=1", result.getPlaybackUrl());
        assertEquals(DIR + "squat.jpg?signed=1", result.getPosterUrl());
        assertEquals(DIR + "squatAngles.mp4?signed=1", result.getAnglesPlaybackUrl());
        assertEquals(DIR + "squatAngles.jpg?signed=1", result.getAnglesPosterUrl());
        assertTrue(result.getMediaExpiresAt() > System.currentTimeMillis());
        assertEquals(exercise.getVideoUrl(), media.stableUrl(result.getPlaybackUrl()));
    }

    @Test
    void doesNotSignOtherResourcesOrRewriteThirdPartyLinks() {
        for (String url : new String[] {ROOT + "other/private.mp4", DIR + "../other.mp4",
                DIR + "%2e%2e%2Fother.mp4", "https://example.com/squat.mp4?auth=abc"}) {
            TrainingExercise exercise = new TrainingExercise();
            exercise.setVideoUrl(url);
            var view = media.present(exercise);
            assertNull(view.getPlaybackUrl());
            assertNull(view.getAnglesPlaybackUrl());
            assertEquals(url, media.stableUrl(url));
        }
        verifyNoInteractions(client);
    }

    @Test
    void rejectsLocalPathsAndStripsSignatureBeforeSaving() {
        TrainingExerciseMapper mapper = mock(TrainingExerciseMapper.class);
        var service = new TrainingExerciseServiceImpl(mapper, media);
        assertThrows(BizException.class, () -> service.updateVideoUrl(1L, "/exercise-videos/squat.mp4"));
        verifyNoInteractions(mapper);
        when(mapper.findById(1L)).thenReturn(new TrainingExercise());
        service.updateVideoUrl(1L, DIR + "squat.mp4?x-oss-signature=" + "x".repeat(510));
        verify(mapper).updateVideoUrl(1L, DIR + "squat.mp4");
    }

    @Test
    void failedUploadNeverReturnsAnAddress() {
        when(client.putObject(eq(BUCKET), startsWith(TrainingExerciseVideoConstant.UPLOADS),
                any(InputStream.class), any(ObjectMetadata.class))).thenThrow(new IllegalStateException());
        var file = new MockMultipartFile("file", "video.mp4", "video/mp4", new byte[]{1});
        assertThrows(BizException.class, () -> media.upload(file, ".mp4"));
    }
}
