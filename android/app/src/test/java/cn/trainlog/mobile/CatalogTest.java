package cn.trainlog.mobile;

import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.json.JSONArray;
import android.app.Application;
import java.nio.charset.StandardCharsets;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class CatalogTest {
    @Test public void offlineLibraryIncludesAllMedia() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        JSONArray rows = new JSONArray(new String(app.getAssets().open("exercises.json").readAllBytes(), StandardCharsets.UTF_8));
        assertEquals(116, rows.length());
        int count = 0;
        for(int i=0; i<rows.length(); i++){
            String video = rows.getJSONObject(i).getString("video");
            if(video.isEmpty()) continue;
            count++;
            for(String kind : new String[]{"raw","drawable"})
                assertNotEquals(0, app.getResources().getIdentifier("move_"+video, kind, app.getPackageName()));
        }
        assertEquals(74, count);
    }
}
