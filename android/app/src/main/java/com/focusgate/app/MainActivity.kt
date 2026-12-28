package com.focusgate.app

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

data class AppRowItem(
    val packageName: String,
    val label: String,
    val icon: Drawable
)

class MainActivity : AppCompatActivity() {

    private lateinit var accStatusText: TextView
    private lateinit var overlayStatusText: TextView
    private lateinit var camStatusText: TextView
    private lateinit var lockedCountText: TextView
    private lateinit var recyclerView: RecyclerView

    private var allApps: List<AppRowItem> = emptyList()
    private var filteredApps: List<AppRowItem> = emptyList()
    private lateinit var adapter: AppListAdapter

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun roundedBg(colorHex: String, radiusDp: Int = 14, strokeHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeHex != null) setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#090D16"))
            setPadding(dp(16), dp(18), dp(16), dp(16))
        }

        // Title
        val title = TextView(this).apply {
            text = "FocusGate — Khóa App Chủ Động"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
        }
        val subtitle = TextView(this).apply {
            text = "Bật 2 quyền bên dưới, sau đó chọn ứng dụng muốn khóa cứng."
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(4), 0, dp(12))
        }
        root.addView(title)
        root.addView(subtitle)

        // Permissions Card
        val permCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#111827", 14, "#1F2937")
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        accStatusText = TextView(this).apply { textSize = 13f }
        overlayStatusText = TextView(this).apply { textSize = 13f; setPadding(0, dp(4), 0, 0) }
        camStatusText = TextView(this).apply { textSize = 13f; setPadding(0, dp(4), 0, dp(10)) }
        permCard.addView(accStatusText)
        permCard.addView(overlayStatusText)
        permCard.addView(camStatusText)

        val permBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val btnAcc = makeBtn("1. Bật Trợ năng", "#0284C7") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        val btnOverlay = makeBtn("2. Hiển thị đè", "#0284C7") {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
        val btnCam = makeBtn("3. Camera", "#334155") {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 101)
        }
        permBtnRow.addView(btnAcc, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
        permBtnRow.addView(btnOverlay, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
        permBtnRow.addView(btnCam, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f))
        permCard.addView(permBtnRow)

        root.addView(permCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        })

        // Quick Actions Row
        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnOpenWeb = makeBtn("Mở FocusGate (Tập / Câu hỏi)", "#10B981", "#06101F") {
            val i = Intent(this, LockActivity::class.java).apply {
                putExtra(LockActivity.EXTRA_STANDALONE_MODE, true)
            }
            startActivity(i)
        }
        val btnLockAll = makeBtn("Khóa lại hết", "#B91C1C") {
            LockPrefs.lockAllNow(this)
            Toast.makeText(this, "Đã khóa lại toàn bộ ứng dụng đã chọn!", Toast.LENGTH_SHORT).show()
        }
        actionRow.addView(btnOpenWeb, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f).apply { rightMargin = dp(8) })
        actionRow.addView(btnLockAll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f))
        root.addView(actionRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        })

        // Search & Count
        lockedCountText = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 0, 0, dp(6))
        }
        root.addView(lockedCountText)

        val searchBox = EditText(this).apply {
            hint = "Tìm ứng dụng (TikTok, Facebook, YouTube...)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.parseColor("#F8FAFC"))
            background = roundedBg("#111827", 10, "#334155")
            setPadding(dp(12), dp(10), dp(12), dp(10))
            textSize = 14f
            isSingleLine = true
        }
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterApps(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        root.addView(searchBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(10)
        })

        // App list
        recyclerView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
        }
        adapter = AppListAdapter()
        recyclerView.adapter = adapter
        root.addView(recyclerView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        loadInstalledApps()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionStatus()
        updateLockedCount()
    }

    private fun makeBtn(label: String, bgHex: String, textHex: String = "#F8FAFC", onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(textHex))
            background = roundedBg(bgHex, 10)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            minimumHeight = dp(42)
            setOnClickListener { onClick() }
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledServices.any { it.resolveInfo.serviceInfo.packageName == packageName }
    }

    private fun refreshPermissionStatus() {
        val accOk = isAccessibilityEnabled()
        accStatusText.text = if (accOk) "✅ Quyền Trợ năng: ĐÃ BẬT" else "❌ Quyền Trợ năng: CHƯA BẬT (bắt buộc)"
        accStatusText.setTextColor(Color.parseColor(if (accOk) "#4ADE80" else "#FCA5A5"))

        val ovOk = Settings.canDrawOverlays(this)
        overlayStatusText.text = if (ovOk) "✅ Hiển thị trên app khác: ĐÃ BẬT" else "⚠️ Hiển thị trên app khác: CHƯA BẬT (khuyên bật)"
        overlayStatusText.setTextColor(Color.parseColor(if (ovOk) "#4ADE80" else "#FDE68A"))

        val camOk = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        camStatusText.text = if (camOk) "✅ Quyền Camera AI: ĐÃ CẤP" else "📷 Quyền Camera AI: chưa cấp (cần nếu dùng Camera đếm rep)"
        camStatusText.setTextColor(Color.parseColor(if (camOk) "#4ADE80" else "#94A3B8"))
    }

    private fun loadInstalledApps() {
        val pm = packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(launchIntent, 0)
        val seen = HashSet<String>()
        val list = mutableListOf<AppRowItem>()
        for (ri in resolved) {
            val pkg = ri.activityInfo.packageName
            if (pkg == packageName || !seen.add(pkg)) continue
            val label = ri.loadLabel(pm)?.toString() ?: pkg
            val icon = ri.loadIcon(pm)
            list.add(AppRowItem(pkg, label, icon))
        }
        val lockedSet = LockPrefs.getLockedPackages(this)
        allApps = list.sortedWith(
            compareByDescending<AppRowItem> { lockedSet.contains(it.packageName) }
                .thenBy { it.label.lowercase() }
        )
        filteredApps = allApps
        adapter.notifyDataSetChanged()
        updateLockedCount()
    }

    private fun filterApps(query: String) {
        val q = query.trim().lowercase()
        filteredApps = if (q.isEmpty()) allApps else allApps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
        adapter.notifyDataSetChanged()
    }

    private fun updateLockedCount() {
        val count = LockPrefs.getLockedPackages(this).size
        lockedCountText.text = "Danh sách ứng dụng trên máy (đang khóa: $count app)"
    }

    inner class AppListAdapter : RecyclerView.Adapter<AppListAdapter.VH>() {

        inner class VH(
            val row: LinearLayout,
            val iconView: ImageView,
            val nameView: TextView,
            val pkgView: TextView,
            val switchView: Switch
        ) : RecyclerView.ViewHolder(row)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val row = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg("#111827", 12, "#1E293B")
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val iconView = ImageView(parent.context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) }
            }
            val textCol = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val nameView = TextView(parent.context).apply {
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#F8FAFC"))
            }
            val pkgView = TextView(parent.context).apply {
                textSize = 11f
                setTextColor(Color.parseColor("#64748B"))
            }
            textCol.addView(nameView)
            textCol.addView(pkgView)

            val sw = Switch(parent.context)
            row.addView(iconView)
            row.addView(textCol)
            row.addView(sw)
            return VH(row, iconView, nameView, pkgView, sw)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = filteredApps[position]
            holder.iconView.setImageDrawable(item.icon)
            holder.nameView.text = item.label
            holder.pkgView.text = item.packageName

            val lockedSet = LockPrefs.getLockedPackages(this@MainActivity)
            holder.switchView.setOnCheckedChangeListener(null)
            holder.switchView.isChecked = lockedSet.contains(item.packageName)
            holder.switchView.setOnCheckedChangeListener { _, isChecked ->
                LockPrefs.setPackageLocked(this@MainActivity, item.packageName, isChecked)
                updateLockedCount()
            }
        }

        override fun getItemCount(): Int = filteredApps.size
    }
}
