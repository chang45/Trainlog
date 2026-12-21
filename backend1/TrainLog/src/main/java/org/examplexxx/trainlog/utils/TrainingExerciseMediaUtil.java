package org.examplexxx.trainlog.utils;

import com.aliyun.oss.OSS;
import com.aliyun.oss.model.CannedAccessControlList;
import com.aliyun.oss.model.ObjectMetadata;
import org.examplexxx.trainlog.entity.TrainingExercise;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.properties.AliOssProperties;
import org.examplexxx.trainlog.vo.TrainingExerciseVO;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.examplexxx.trainlog.constant.TrainingExerciseVideoConstant.*;

@Component
public class TrainingExerciseMediaUtil {
    private final OSS client;
    private final String bucket;
    private final String origin;

    public TrainingExerciseMediaUtil(@Lazy OSS client, AliOssProperties properties) {
        this.client = client;
        this.bucket = properties.getBucketName();
        this.origin = "https://" + bucket + "." + properties.getEndpoint() + "/";
    }

    /** 只签发当前桶内指定目录的教学素材，禁止利用可编辑地址读取其他对象。 */
    private String mediaKey(String url) {
        if (url == null || !url.startsWith(origin)) {
            return null;
        }
        String key = url.substring(origin.length()).split("[?#]", 2)[0];
        return MEDIA_KEY.matcher(key).matches() ? key : null;
    }

    public String stableUrl(String url) {
        String key = mediaKey(url);
        return key == null ? url : origin + key;
    }

    public TrainingExerciseVO present(TrainingExercise exercise) {
        TrainingExerciseVO view = new TrainingExerciseVO(exercise);
        String video = mediaKey(exercise.getVideoUrl());
        String cover = mediaKey(exercise.getCoverUrl());
        if (video == null && cover == null) {
            return view;
        }
        Date expires = Date.from(Instant.now().plus(SIGNED_URL_TTL));
        view.setMediaExpiresAt(expires.getTime());
        if (video != null) {
            view.setVideoUrl(origin + video);
            view.setPlaybackUrl(sign(video, expires));
        }
        if (cover != null) {
            view.setCoverUrl(origin + cover);
            view.setPosterUrl(sign(cover, expires));
        }
        if (SQUAT.equals(video)) {
            view.setAnglesPlaybackUrl(sign(ANGLES_VIDEO, expires));
            view.setAnglesPosterUrl(sign(ANGLES_POSTER, expires));
        }
        return view;
    }

    private String sign(String key, Date expires) {
        try {
            return client.generatePresignedUrl(bucket, key, expires).toExternalForm();
        } catch (RuntimeException ex) {
            throw new BizException(ErrorCode.VIDEO_SIGN_FAILED);
        }
    }

    public String upload(MultipartFile file, String extension) {
        String key = UPLOADS + UUID.randomUUID() + extension;
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(file.getSize());
        metadata.setContentType(file.getContentType());
        metadata.setObjectAcl(CannedAccessControlList.Private);
        try (InputStream stream = file.getInputStream()) {
            client.putObject(bucket, key, stream, metadata);
            return origin + key;
        } catch (IOException | RuntimeException ex) {
            throw new BizException(ErrorCode.VIDEO_UPLOAD_FAILED);
        }
    }
}
