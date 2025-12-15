package com.example.ecopal;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

public class DetailActivity extends AppCompatActivity {

    private TextView tvBin, tvReason;
    private LinearLayout headerLayout;
    private Button btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        // 1. 绑定控件
        tvBin = findViewById(R.id.tvBinName);
        tvReason = findViewById(R.id.tvReason);
        btnBack = findViewById(R.id.btnBack);
        headerLayout = findViewById(R.id.headerLayout);

        // 2. 接收搜索关键词
        String searchKeyword = getIntent().getStringExtra("ITEM_NAME");
        if (searchKeyword == null) searchKeyword = "Unknown";

        // 3. 联网查询垃圾分类信息
        fetchWasteInfo(searchKeyword);

        // 4. 🔥 核心修改：按钮变成了纯粹的“返回”功能
        // 取消了之前的 "Log to Cloud" 录入功能
        btnBack.setText("Back");
        btnBack.setOnClickListener(v -> {
            finish(); // 关闭当前页面，返回主页
        });
    }

    // --- 网络请求: 仅查询信息 (Read Only) ---
    private void fetchWasteInfo(String keyword) {
        // 设置加载状态
        tvBin.setText("SEARCHING...");
        tvReason.setText("Checking database for '" + keyword + "'...");
        headerLayout.setBackgroundColor(Color.GRAY);

        new Thread(() -> {
            try {
                // ⚠️ 请确保端口号与你电脑一致 (8888 或 8889 或 80)
                String apiUrl = "http://10.0.2.2:8888/API/search_waste.php";
                String postData = "keyword=" + URLEncoder.encode(keyword, "UTF-8");

                URL url = new URL(apiUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.getOutputStream().write(postData.getBytes());

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder result = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) result.append(line);

                JSONObject json = new JSONObject(result.toString());
                String status = json.optString("status");

                runOnUiThread(() -> {
                    if ("success".equals(status)) {
                        JSONObject data = json.optJSONObject("data");
                        if (data != null) {
                            String binType = data.optString("bin_type", "Unknown");
                            String reason = data.optString("reason", "No reason provided.");
                            String officialName = data.optString("item_name", keyword);

                            // 更新 UI 显示分类结果
                            updateUIByBinType(binType, reason, officialName);
                        }
                    } else {
                        // 没查到
                        tvBin.setText("UNKNOWN ITEM");
                        tvReason.setText("Sorry, '" + keyword + "' is not in our database.");
                        headerLayout.setBackgroundColor(Color.DKGRAY);
                    }
                });

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    tvBin.setText("ERROR");
                    tvReason.setText("Connection failed.");
                });
            }
        }).start();
    }

    // --- 辅助方法：改变颜色和文字 ---
    private void updateUIByBinType(String binType, String reason, String name) {
        tvBin.setText(binType.toUpperCase());
        tvReason.setText(reason);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(name);
        }

        // 颜色映射
        String type = binType.toLowerCase();
        if (type.contains("general")) {
            headerLayout.setBackgroundColor(getColor(R.color.waste_red));
        } else if (type.contains("plastic") || type.contains("recycle")) {
            headerLayout.setBackgroundColor(getColor(R.color.eco_primary));
        } else if (type.contains("e-waste") || type.contains("battery")) {
            headerLayout.setBackgroundColor(android.graphics.Color.parseColor("#FF9800"));
        } else if (type.contains("glass")|| type.contains("coffee")) {
            headerLayout.setBackgroundColor(android.graphics.Color.parseColor("#00BCD4"));
        } else if (type.contains("food") || type.contains("organic")) {
            headerLayout.setBackgroundColor(android.graphics.Color.parseColor("#795548"));
        } else {
            headerLayout.setBackgroundColor(Color.GRAY);
        }

        tvBin.setTextColor(Color.WHITE);
    }
}
