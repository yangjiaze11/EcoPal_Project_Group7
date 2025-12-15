package com.example.ecopal;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 绑定界面布局
        setContentView(R.layout.activity_splash);

        // 1. 尝试隐藏顶部的标题栏（让启动页全屏更好看）
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        // 2. 核心逻辑：延迟 2秒 后跳转
        // 使用 Looper.getMainLooper() 是为了确保在主线程运行，防止报错
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                // 创建跳转命令：从 SplashActivity -> MainActivity
                Intent intent = new Intent(SplashActivity.this, LoginActivity.class);
                startActivity(intent);

                // 关闭当前页面（这样用户进入主页后，按返回键不会回到启动页）
                finish();
            }
        }, 2000); // 这里的 2000 代表 2000毫秒（即 2秒）
    }
}