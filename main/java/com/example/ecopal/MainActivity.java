package com.example.ecopal;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.HashMap;

public class MainActivity extends AppCompatActivity {

    // 变量声明
    private View dotPizza, dotBottle, dotCoffee, dotBattery;
    private HashMap<String, Integer> unclaimedMap = new HashMap<>(); // 存储待领取记录的ID

    private SharedPreferences prefs;
    private String studentId;

    // API URLS
    private static final String API_BASE_URL = "http://10.0.2.2:8888/API/";
    private static final String API_GET_POINTS = API_BASE_URL + "get_points.php";
    private static final String API_SEARCH_WASTE = API_BASE_URL + "search_waste.php";
    private static final String API_GET_UNCLAIMED = API_BASE_URL + "get_unclaimed.php";
    private static final String API_CLAIM_POINTS = API_BASE_URL + "claim_points.php";


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 1. 初始化 SharedPreferences 和 studentId
        prefs = getSharedPreferences("EcoPalPrefs", MODE_PRIVATE);
        studentId = prefs.getString("STUDENT_ID", "Student");

        // --- UI 绑定 ---
        TextView tvWelcome = findViewById(R.id.tvWelcome);
        View cardPoints = findViewById(R.id.cardPoints);
        Button btnPizza = findViewById(R.id.btnPizza);
        Button btnBottle = findViewById(R.id.btnBottle);
        Button btnCoffee = findViewById(R.id.btnCoffee);
        Button btnBattery = findViewById(R.id.btnBattery);

        // 绑定圆点
        dotPizza = findViewById(R.id.dotPizza);
        dotBottle = findViewById(R.id.dotBottle);
        dotCoffee = findViewById(R.id.dotCoffee);
        dotBattery = findViewById(R.id.dotBattery);

        // 4. 设置监听器

        // 欢迎语/退出登录
        tvWelcome.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Log Out")
                    .setMessage("Are you sure you want to log out?")
                    .setPositiveButton("Yes", (dialog, which) -> {
                        prefs.edit().clear().apply();
                        Intent intent = new Intent(MainActivity.this, LoginActivity.class);
                        startActivity(intent);
                        finish();
                    })
                    .setNegativeButton("No", null)
                    .show();
        });

        // 积分卡片/排行榜
        cardPoints.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, LeaderboardActivity.class);
            startActivity(intent);
        });

        // 长按重置积分（调试用）
        cardPoints.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("DEBUG: Reset Points")
                    .setMessage("Reset your total points to 0?")
                    .setPositiveButton("Yes", (dialog, which) -> {
                        prefs.edit().putInt("points", 0).apply();
                        updateUI();
                        Toast.makeText(this, "Points Reset!", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("No", null)
                    .show();
            return true;
        });

        // 搜索功能
        SearchView searchView = findViewById(R.id.searchView);
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                openDetail(query);
                searchView.setQuery("", false);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                return false;
            }
        });

        // 领取按钮 (恢复功能)
        btnPizza.setOnClickListener(v -> handleClaimClick("Pizza Box"));
        btnBottle.setOnClickListener(v -> handleClaimClick("Plastic Bottle"));
        btnCoffee.setOnClickListener(v -> handleClaimClick("Coffee Cup"));
        btnBattery.setOnClickListener(v -> handleClaimClick("Used Battery"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 1. 显示本地已知的积分
        updateUI();
        // 2. 异步同步服务器积分 (修复积分显示延迟)
        syncPointsFromServer();
        // 3. 检查是否有未领取积分 (恢复红点功能)
        checkForUnclaimedItems();
    }

    private void updateUI() {
        // 1. 从本地存储中读取最新的积分
        int points = prefs.getInt("points", 0);

        // 2. 绑定 UI 元素
        TextView tvWelcome = findViewById(R.id.tvWelcome);
        TextView tvPoints = findViewById(R.id.tvTotalPoints);

        // 3. 更新 UI
        if (tvWelcome != null) {
            tvWelcome.setText("Welcome Back, " + studentId);
        }

        if (tvPoints != null) {
            tvPoints.setText(String.format("%,d pts", points));
        }
    }

    // 👇 积分同步方法 (确保登录后积分立即显示)
    private void syncPointsFromServer() {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(API_GET_POINTS);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);

                String postData = "student_id=" + URLEncoder.encode(studentId, "UTF-8");
                conn.getOutputStream().write(postData.getBytes());

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder result = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) result.append(line);

                JSONObject json = new JSONObject(result.toString());

                runOnUiThread(() -> {
                    if ("success".equals(json.optString("status"))) {
                        JSONObject dataObj = json.optJSONObject("data");
                        if (dataObj != null) {
                            int latestPoints = dataObj.optInt("points", 0);

                            prefs.edit().putInt("points", latestPoints).apply();

                            updateUI();
                        }
                    }
                });

            } catch (Exception e) {
                Log.e("MainActivity", "Error syncing points", e);
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    // 👇 恢复搜索功能逻辑
    private void openDetail(String query) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String apiUrl = API_SEARCH_WASTE;
                String postData = "keyword=" + URLEncoder.encode(query, "UTF-8");

                URL url = new URL(apiUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.getOutputStream().write(postData.getBytes());

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) response.append(line);

                JSONObject jsonResponse = new JSONObject(response.toString());
                String status = jsonResponse.optString("status");

                runOnUiThread(() -> {
                    if ("success".equals(status)) {
                        JSONObject data = jsonResponse.optJSONObject("data");

                        if (data != null) {
                            Intent intent = new Intent(MainActivity.this, DetailActivity.class);
                            intent.putExtra("ITEM_NAME", data.optString("item_name"));
                            intent.putExtra("BIN_TYPE", data.optString("bin_type"));
                            intent.putExtra("REASON", data.optString("reason"));
                            startActivity(intent);
                        }
                    } else if ("not_found".equals(status)) {
                        Toast.makeText(MainActivity.this, "Item not found. Please try another keyword.", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(MainActivity.this, "Search failed: " + jsonResponse.optString("message"), Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                Log.e("MainActivity", "Search network error", e);
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "Network Error or JSON parsing failed.", Toast.LENGTH_LONG).show();
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    // 👇 恢复检查未领取积分的功能 (红点)
    private void checkForUnclaimedItems() {
        unclaimedMap.clear();
        // 隐藏所有红点
        dotPizza.setVisibility(View.GONE);
        dotBottle.setVisibility(View.GONE);
        dotCoffee.setVisibility(View.GONE);
        dotBattery.setVisibility(View.GONE);

        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(API_GET_UNCLAIMED);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);

                String postData = "student_id=" + URLEncoder.encode(studentId, "UTF-8");
                conn.getOutputStream().write(postData.getBytes());

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder result = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) result.append(line);

                JSONObject json = new JSONObject(result.toString());

                runOnUiThread(() -> {
                    if ("success".equals(json.optString("status"))) {
                        JSONArray items = json.optJSONArray("items");
                        if (items != null) {
                            // 遍历所有未领取的记录
                            for (int i = 0; i < items.length(); i++) {
                                JSONObject item = items.optJSONObject(i);
                                if (item != null) {
                                    String itemName = item.optString("item_name");
                                    int logId = item.optInt("id");

                                    // 存储 Log ID，用于后续的 claimPoints
                                    unclaimedMap.put(itemName, logId);

                                    // 显示对应的红点
                                    if (itemName.contains("Pizza")) dotPizza.setVisibility(View.VISIBLE);
                                    else if (itemName.contains("Bottle")) dotBottle.setVisibility(View.VISIBLE);
                                    else if (itemName.contains("Coffee")) dotCoffee.setVisibility(View.VISIBLE);
                                    else if (itemName.contains("Battery")) dotBattery.setVisibility(View.VISIBLE);
                                }
                            }
                        }
                    } else if ("empty".equals(json.optString("status"))) {
                        // 没有任何未领取的记录
                    } else {
                        Toast.makeText(MainActivity.this, "Failed to check unclaimed items: " + json.optString("message"), Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                Log.e("MainActivity", "Error checking unclaimed items", e);
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    // 👇 恢复处理按钮点击事件的方法
    private void handleClaimClick(String categoryKey) {
        if (unclaimedMap.containsKey(categoryKey)) {
            int logId = unclaimedMap.get(categoryKey);

            // 弹出确认对话框
            new AlertDialog.Builder(this)
                    .setTitle("Claim Points")
                    .setMessage("Claim 10 points for " + categoryKey + "?")
                    .setPositiveButton("Claim", (dialog, which) -> {
                        claimPoints(logId, categoryKey);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            Toast.makeText(this, "No unclaimed points available for " + categoryKey, Toast.LENGTH_SHORT).show();
        }
    }

    // 👇 恢复执行积分领取操作的方法
    private void claimPoints(int logId, String itemName) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(API_CLAIM_POINTS);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);

                String postData = "student_id=" + URLEncoder.encode(studentId, "UTF-8") +
                        "&log_id=" + logId;
                conn.getOutputStream().write(postData.getBytes());

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder result = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) result.append(line);

                JSONObject json = new JSONObject(result.toString());

                runOnUiThread(() -> {
                    if ("success".equals(json.optString("status"))) {
                        Toast.makeText(this, "Claim Success! Points updated.", Toast.LENGTH_LONG).show();

                        // 1. 立即更新本地积分 (假设每次领取 10 分)
                        int newPoints = prefs.getInt("points", 0) + 10;
                        prefs.edit().putInt("points", newPoints).apply();

                        // 2. 刷新 UI 和红点状态
                        updateUI();
                        checkForUnclaimedItems();
                    } else {
                        Toast.makeText(this, "Claim Failed: " + json.optString("message"), Toast.LENGTH_LONG).show();
                        // 领取失败后，也应重新检查红点状态，以防万一
                        checkForUnclaimedItems();
                    }
                });

            } catch (Exception e) {
                Log.e("MainActivity", "Error claiming points", e);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Network Error during claim.", Toast.LENGTH_LONG).show();
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }
}