package org.examplexxx.trainlog.constant;

import java.time.Duration;
import java.util.Set;
import java.util.regex.Pattern;

public final class TrainingExerciseVideoConstant {

    public static final int MAX_URL_LENGTH = 500;
    public static final String LIBRARY = "exercise-videos/0e2c52cbcfcb/";
    public static final String UPLOADS = "exercise-videos/uploads/";
    public static final String SQUAT = LIBRARY + "squat.mp4";
    public static final String ANGLES_VIDEO = LIBRARY + "squatAngles.mp4";
    public static final String ANGLES_POSTER = LIBRARY + "squatAngles.jpg";
    public static final Duration SIGNED_URL_TTL = Duration.ofHours(1);
    public static final Pattern MEDIA_KEY = Pattern.compile(
            Pattern.quote(LIBRARY) + "[a-zA-Z]+\\.(?:mp4|jpg)|"
            + Pattern.quote(UPLOADS) + "[0-9a-f-]{36}\\.(?:mp4|webm|ogg|mov)");
    public static final Set<String> WEB_SCHEMES = Set.of("http", "https");
    public static final Pattern BILIBILI_HOST = Pattern.compile(
            "(?:^|\\.)(?:bilibili\\.com|bilibili\\.tv|b23\\.tv|bili2233\\.cn)\\.?$",
            Pattern.CASE_INSENSITIVE);

    private TrainingExerciseVideoConstant() {
    }
}
