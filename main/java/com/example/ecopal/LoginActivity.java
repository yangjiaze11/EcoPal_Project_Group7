package com.example.ecopal;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

public class LoginActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        EditText etStudentId = findViewById(R.id.etStudentId);
        EditText etPassword = findViewById(R.id.etPassword);
        Button btnLogin = findViewById(R.id.btnLogin);

        btnLogin.setOnClickListener(v -> {
            String studentId = etStudentId.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (studentId.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter Student ID and Password", Toast.LENGTH_SHORT).show();
                return;
            }

            // 开始登录请求
            loginUser(studentId, password);
        });
    }

    private void loginUser(String studentId, String password) {
        new Thread(() -> {
            try {
                // ⚠️ 记得检查端口号 (MAMP: 8889, XAMPP: 80 或留空)
                String apiUrl = "http://10.0.2.2:8888/API/login.php";

                String postData = "student_id=" + URLEncoder.encode(studentId, "UTF-8") +
                        "&password=" + URLEncoder.encode(password, "UTF-8");

                URL url = new URL(apiUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.getOutputStream().write(postData.getBytes());

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();

                // 解析 JSON
                JSONObject jsonResponse = new JSONObject(response.toString());
                String status = jsonResponse.optString("status");
                String message = jsonResponse.optString("message");

                runOnUiThread(() -> {
                    if ("success".equals(status)) {
                        // --- 1. 提取积分 ---
                        int dbPoints = 0;
                        JSONObject dataObj = jsonResponse.optJSONObject("data");
                        if (dataObj != null) {
                            dbPoints = dataObj.optInt("points", 0);
                        }

                        // --- 2. 保存登录状态 ---
                        SharedPreferences prefs = getSharedPreferences("EcoPalPrefs", MODE_PRIVATE);

                        // 🔥 关键 FIX: 将 apply() 替换为 commit()
                        // commit() 强制同步写入，确保数据在跳转到 MainActivity 前保存完成
                        boolean committed = prefs.edit()
                                .putString("STUDENT_ID", studentId)
                                .putInt("points", dbPoints)
                                .commit(); // <-- 强制同步写入

                        if (committed) {
                            Toast.makeText(this, "Login Successful!", Toast.LENGTH_SHORT).show();

                            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                            startActivity(intent);
                            finish();
                        } else {
                            Toast.makeText(this, "Failed to save login data.", Toast.LENGTH_LONG).show();
                        }
                    } else {
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    Toast.makeText(this, "Connection Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }
}