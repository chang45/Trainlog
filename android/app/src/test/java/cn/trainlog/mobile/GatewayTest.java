package cn.trainlog.mobile;

import android.app.Application;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import java.io.*;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import javax.net.ssl.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class GatewayTest {
    // 仅本地联调时运行。使用打包的证书验证网关，不需要测试账号。
    @Test public void captchaAndAuthBoundary() throws Exception {
        Assume.assumeTrue("1".equals(System.getenv("TRAINLOG_GATEWAY_TEST")));
        Application app=RuntimeEnvironment.getApplication();
        String address=app.getString(R.string.server);
        int id=app.getResources().getIdentifier("lan_cert","raw",app.getPackageName());
        KeyStore keys=KeyStore.getInstance(KeyStore.getDefaultType());
        keys.load(null,null);
        try(InputStream input=app.getResources().openRawResource(id)){
            keys.setCertificateEntry("lan",CertificateFactory.getInstance("X.509").generateCertificate(input));
        }
        TrustManagerFactory trust=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(keys);
        SSLContext context=SSLContext.getInstance("TLS");
        context.init(null,trust.getTrustManagers(),null);
        SSLSocketFactory original=HttpsURLConnection.getDefaultSSLSocketFactory();
        try{
            HttpsURLConnection.setDefaultSSLSocketFactory(context.getSocketFactory());
            Api api=new Api(address,null);
            JSONObject captcha=(JSONObject)api.get("/captcha");
            assertFalse(captcha.getString("id").isEmpty());
            assertTrue(captcha.getString("image").length()>100);
            Api invalid=new Api(address,Logbook.obj("token","invalid-test-token"));
            for(String path:new String[]{"/auth/me","/training/records","/diet/records","/workouts/sessions",
                "/diet/tasks/008d1555-c388-4122-b7e1-9fcd9d817a05"})
                assertTrue(path,assertThrows(Api.Error.class,()->invalid.get(path)).expired);
            assertTrue(assertThrows(Api.Error.class,()->invalid.call("POST","/diet/recognize/async",Logbook.obj())).expired);
        } finally {
            HttpsURLConnection.setDefaultSSLSocketFactory(original);
        }
    }
}
