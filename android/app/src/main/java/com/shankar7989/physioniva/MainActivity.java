package com.shankar7989.physioniva;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import android.os.Handler;
import android.os.Looper;

import androidx.webkit.WebViewAssetLoader;

import com.google.firebase.FirebaseException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

public final class MainActivity extends Activity {
    private static final int CAMERA_PERMISSION_REQUEST = 10;
    private static final int FILE_CHOOSER_REQUEST = 11;
    private static final String APP_ASSET_HOST = "appassets.androidplatform.net";

    private WebView webView;
    private PermissionRequest pendingCameraRequest;
    private ValueCallback<Uri[]> pendingFileChooser;
    private String verificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private final FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(
                    WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (APP_ASSET_HOST.equals(uri.getHost())) {
                    return false;
                }
                if ("https".equals(uri.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (ActivityNotFoundException exception) {
                        return true;
                    }
                }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                boolean cameraOnly = request.getResources().length == 1
                        && PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(request.getResources()[0]);
                boolean appOrigin = APP_ASSET_HOST.equals(request.getOrigin().getHost());
                if (!cameraOnly || !appOrigin) {
                    request.deny();
                    return;
                }

                if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    request.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                } else {
                    pendingCameraRequest = request;
                    requestPermissions(
                            new String[]{Manifest.permission.CAMERA},
                            CAMERA_PERMISSION_REQUEST
                    );
                }
            }

            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams) {
                if (pendingFileChooser != null) {
                    pendingFileChooser.onReceiveValue(null);
                }
                pendingFileChooser = filePathCallback;
                try {
                    startActivityForResult(fileChooserParams.createIntent(), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (ActivityNotFoundException exception) {
                    pendingFileChooser = null;
                    filePathCallback.onReceiveValue(null);
                    return false;
                }
            }
        });

        webView.addJavascriptInterface(new FirebasePhoneAuthBridge(), "PhysionivaFirebase");
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG);
        webView.loadUrl("https://" + APP_ASSET_HOST + "/assets/index.html");
    }

    public final class FirebasePhoneAuthBridge {
        @JavascriptInterface
        public void startVerification(String mobile) {
            runOnUiThread(() -> {
                if (mobile == null || !mobile.matches("[6-9]\\d{9}")) {
                    sendAuthResult("error", "Enter a valid 10-digit Indian mobile number.", null);
                    return;
                }
                String phoneNumber = "+91" + mobile;
                PhoneAuthOptions.Builder builder = PhoneAuthOptions.newBuilder(firebaseAuth)
                        .setPhoneNumber(phoneNumber)
                        .setTimeout(60L, TimeUnit.SECONDS)
                        .setActivity(MainActivity.this)
                        .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                            @Override
                            public void onCodeSent(String id, PhoneAuthProvider.ForceResendingToken token) {
                                verificationId = id;
                                resendToken = token;
                                sendAuthResult("codeSent", null, null);
                            }

                            @Override
                            public void onVerificationCompleted(PhoneAuthCredential credential) {
                                signInWithCredential(credential);
                            }

                            @Override
                            public void onVerificationFailed(FirebaseException exception) {
                                sendAuthResult("error", exception.getLocalizedMessage(), null);
                            }
                        });
                if (resendToken != null) {
                    builder.setForceResendingToken(resendToken);
                }
                try {
                    PhoneAuthProvider.verifyPhoneNumber(builder.build());
                } catch (IllegalArgumentException | IllegalStateException exception) {
                    sendAuthResult(
                            "error",
                            "Could not start phone verification. Check your connection and try again.",
                            null
                    );
                }
            });
        }

        @JavascriptInterface
        public void verifyCode(String code) {
            runOnUiThread(() -> {
                if (verificationId == null || code == null || !code.matches("\\d{6}")) {
                    sendAuthResult("error", "Enter the 6-digit verification code.", null);
                    return;
                }
                try {
                    PhoneAuthCredential credential =
                            PhoneAuthProvider.getCredential(verificationId, code);
                    signInWithCredential(credential);
                } catch (IllegalArgumentException | IllegalStateException exception) {
                    sendAuthResult("error", "Could not verify the code. Please try again.", null);
                }
            });
        }

        @JavascriptInterface
        public void signOut() {
            firebaseAuth.signOut();
        }
    }

    private void signInWithCredential(PhoneAuthCredential credential) {
        firebaseAuth.signInWithCredential(credential)
                .addOnSuccessListener(result -> {
                    String uid = result.getUser() == null ? null : result.getUser().getUid();
                    sendAuthResult("verified", null, uid);
                })
                .addOnFailureListener(error ->
                        sendAuthResult("error", error.getLocalizedMessage(), null));
    }

    private void sendAuthResult(String event, String message, String uid) {
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("event", event);
                payload.put("message", message == null ? JSONObject.NULL : message);
                payload.put("uid", uid == null ? JSONObject.NULL : uid);
                String json = payload.toString();
                webView.evaluateJavascript(
                        "window.onPhysionivaFirebaseAuth(" + json + ");",
                        null
                );
            } catch (JSONException exception) {
                webView.evaluateJavascript(
                        "window.onPhysionivaFirebaseAuth({event:'error',message:'Authentication failed.'});",
                        null
                );
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != CAMERA_PERMISSION_REQUEST || pendingCameraRequest == null) {
            return;
        }

        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            pendingCameraRequest.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
        } else {
            pendingCameraRequest.deny();
        }
        pendingCameraRequest = null;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != FILE_CHOOSER_REQUEST || pendingFileChooser == null) {
            return;
        }
        Uri[] result = resultCode == RESULT_OK
                ? WebChromeClient.FileChooserParams.parseResult(resultCode, data)
                : null;
        pendingFileChooser.onReceiveValue(result);
        pendingFileChooser = null;
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (pendingCameraRequest != null) {
            pendingCameraRequest.deny();
            pendingCameraRequest = null;
        }
        if (pendingFileChooser != null) {
            pendingFileChooser.onReceiveValue(null);
            pendingFileChooser = null;
        }
        webView.destroy();
        super.onDestroy();
    }
}
