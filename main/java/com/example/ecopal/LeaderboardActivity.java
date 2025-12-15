package com.example.ecopal;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class LeaderboardActivity extends AppCompatActivity {

    private static final String API_URL = "http://10.0.2.2:8888/API/get_leaderboard.php";

    private TextView tvTopID;
    private TextView tvTopPoints;
    private TextView tvMyPoints;

    private SharedPreferences prefs;
    private String myId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leaderboard);

        // --- 1. 初始化绑定 ---
        prefs = getSharedPreferences("EcoPalPrefs", MODE_PRIVATE);
        myId = prefs.getString("STUDENT_ID", "Student");
        int myPoints = prefs.getInt("points", 0);

        // 绑定 YOU 卡片
        TextView tvMyID = findViewById(R.id.tvMyID);
        tvMyPoints = findViewById(R.id.tvMyPoints);

        // 绑定顶部 Rank 1 组件 (来自 activity_leaderboard.xml)
        tvTopID = findViewById(R.id.tvTopID);
        tvTopPoints = findViewById(R.id.tvTopPoints);

        // 显示自己的学号 (积分会在 fetchLeaderboard 中根据服务器数据更新)
        tvMyID.setText("ID: " + myId);
        tvMyPoints.setText(myPoints + " pts");

        // 调用动态获取方法
        fetchLeaderboard();

        // --- 2. 返回主页按钮 ---
        Button btnBackHome = findViewById(R.id.btnBackHome);
        if (btnBackHome != null) {
            btnBackHome.setOnClickListener(v -> finish());
        }
    }

    // --- 辅助方法：填充排行榜行数据 (保留) ---
    private void setupRow(int includeId, String rank, String name, String score) {
        View row = findViewById(includeId);
        if (row != null) {
            TextView tvRank = row.findViewById(R.id.tvRank);
            TextView tvName = row.findViewById(R.id.tvName);
            TextView tvScore = row.findViewById(R.id.tvScore);

            tvRank.setText(rank);
            tvName.setText(name);
            tvScore.setText(score);
        }
    }

    // 👇 更新顶部 Rank 1 的 UI
    private void updateTopRankUI(String id, String points) {
        if (tvTopID != null) tvTopID.setText(id);
        if (tvTopPoints != null) tvTopPoints.setText(points);
    }

    // 👇 最终修正后的 fetchLeaderboard 方法
    private void fetchLeaderboard() {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(API_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) response.append(line);

                JSONObject json = new JSONObject(response.toString());

                runOnUiThread(() -> {
                    if ("success".equals(json.optString("status"))) {
                        JSONArray items = json.optJSONArray("data");

                        if (items != null && items.length() > 0) {

                            // --- 步骤 A: 处理 Rank 1 (数组索引 0) 和 YOU 卡片 ---
                            JSONObject rank1User = items.optJSONObject(0);
                            String rank1ID = rank1User.optString("student_id", "N/A");
                            int rank1Points = rank1User.optInt("points", 0);
                            String rank1PointsStr = String.format("%,d Points", rank1Points);

                            // 1. 更新顶部 Rank 1 UI
                            updateTopRankUI(rank1ID, rank1PointsStr);

                            // 2. 强制同步本地积分和更新 YOU 卡片
                            if (myId.equals(rank1ID)) {
                                // 如果我是 Rank 1，则使用 Rank 1 的积分
                                prefs.edit().putInt("points", rank1Points).apply();
                                tvMyPoints.setText(String.format("%,d pts", rank1Points));
                            } else {
                                // 如果我不是 Rank 1，遍历查找我的积分并更新本地存储和 UI
                                boolean foundMyPoints = false;
                                for (int i = 0; i < items.length(); i++) {
                                    JSONObject user = items.optJSONObject(i);
                                    if (myId.equals(user.optString("student_id"))) {
                                        int myLatestPoints = user.optInt("points", 0);
                                        prefs.edit().putInt("points", myLatestPoints).apply();
                                        tvMyPoints.setText(String.format("%,d pts", myLatestPoints));
                                        foundMyPoints = true;
                                        break;
                                    }
                                }
                                // 如果排行榜中没有找到我的积分，则显示本地的旧积分。
                                if (!foundMyPoints) {
                                    int currentLocalPoints = prefs.getInt("points", 0);
                                    tvMyPoints.setText(String.format("%,d pts", currentLocalPoints));
                                }
                            }

                            // --- 步骤 B: 处理 Rank 2 到 Rank 5 ---
                            int[] rankIds = {R.id.rank2, R.id.rank3, R.id.rank4, R.id.rank5};

                            // i 循环 Rank 2 到 Rank 5 的占位符
                            for (int i = 0; i < rankIds.length; i++) {
                                // 数组索引：Rank 2 对应 items[1], Rank 3 对应 items[2]
                                int dataIndex = i + 1;

                                if (dataIndex < items.length()) {
                                    JSONObject user = items.optJSONObject(dataIndex);

                                    String rank = String.valueOf(dataIndex + 1); // 排名：2, 3, 4, 5
                                    String id = user.optString("student_id", "N/A");
                                    int points = user.optInt("points", 0);
                                    String pointsStr = String.format("%,d pts", points);

                                    setupRow(rankIds[i], rank, id, pointsStr);
                                } else {
                                    // 数据不足，清空静态数据
                                    setupRow(rankIds[i], String.valueOf(dataIndex + 1), "---", "0 pts");
                                }
                            }
                        } else {
                            // 如果 items 为空，清空排行榜所有数据
                            updateTopRankUI("N/A", "0 Points");
                            int[] rankIds = {R.id.rank2, R.id.rank3, R.id.rank4, R.id.rank5};
                            for (int i = 0; i < rankIds.length; i++) {
                                setupRow(rankIds[i], String.valueOf(i + 2), "---", "0 pts");
                            }
                        }
                    } else {
                        // Toast.makeText(LeaderboardActivity.this, "加载排行榜失败: " + json.optString("message"), Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                Log.e("LeaderboardActivity", "Network or JSON error", e);
                runOnUiThread(() -> {
                    Toast.makeText(LeaderboardActivity.this, "网络连接失败，请检查服务器", Toast.LENGTH_LONG).show();
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }
}
