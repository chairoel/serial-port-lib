package com.mascill.serialport.sample

// import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
// import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import android.widget.ToggleButton
// import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
// import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.mascill.serialport.BaudRate
import com.mascill.serialport.DeviceInfo
import com.mascill.serialport.HardwareSerialInfo
import com.mascill.serialport.Parity
import com.mascill.serialport.SerialModuleAccess
import com.mascill.serialport.sample.databinding.ActivityClassicMainBinding
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Original XML sample screen, kept so the previous layout can still be opened.
 *
 * Behavior matches the pre-Compose [MainActivity]: same serial controls, hardware
 * serial card, and persisted send form. Does not kill the process on destroy, so
 * the user can return to the Compose launcher.
 */
class ClassicMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityClassicMainBinding

    private val serialAccess = SerialModuleAccess()
    private val deviceInfo = DeviceInfo()

    private lateinit var etDisplayData: EditText
    private lateinit var etInputData: EditText
    private lateinit var etTimeSendData: EditText
    private lateinit var etManualPortName: EditText
    private lateinit var swMode: SwitchCompat
    private var hardwareSerial: HardwareSerialInfo? = null

    private var assistData: AssistBean = AssistBean()
    private var isConnected: Boolean = false
    private var isDockModel: Boolean = false

    private lateinit var portAdapter: HintAdapter

    private val spinnerPrefs: SharedPreferences by lazy {
        getSharedPreferences(PREFS_SPINNER, MODE_PRIVATE)
    }

    // Optional: request READ_PHONE_STATE for the Build.getSerial() fallback.
    // private val phonePermissionLauncher = registerForActivityResult(
    //     ActivityResultContracts.RequestPermission(),
    // ) {
    //     loadHardwareSerial()
    // }

    private class HintAdapter(
        context: Context,
        layoutId: Int,
        data: MutableList<String>,
    ) : ArrayAdapter<String>(context, layoutId, data) {
        override fun isEnabled(position: Int): Boolean = position != 0
        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
            return super.getDropDownView(position, convertView, parent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityClassicMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        etDisplayData = binding.editTextRecDisp1
        etInputData = binding.editTextCOMA
        etTimeSendData = binding.editTextTimeCOMA
        etManualPortName = binding.editTextManualPort
        swMode = binding.swMode

        binding.btnCopySerial.setOnClickListener { copyHardwareSerial() }
        binding.btnRefreshSerial.setOnClickListener { loadHardwareSerial() }
        loadHardwareSerial()
        // requestPhonePermissionThenLoadSerial()

        lifecycleScope.launch {
            serialAccess.incoming.collect { payload ->
                withContext(Dispatchers.Main) {
                    if (isConnected) {
                        etDisplayData.append(String(payload))
                    }
                }
            }
        }

        swMode.setOnCheckedChangeListener { _, isChecked ->
            isDockModel = isChecked
            showMessage(if (isChecked) "Fitur diaktifkan" else "Fitur dinonaktifkan")
            if (isChecked) {
                lifecycleScope.launch {
                    val tty = serialAccess.getSerialDeviceTtyUSB()
                    showMessage(tty ?: "Dock ttyUSB tidak ditemukan")
                }
            }
        }

        binding.btnClear.setOnClickListener {
            etDisplayData.setText("")
            etInputData.setText("")
        }

        binding.btnSendData.setOnClickListener {
            if (!serialAccess.isConnected) {
                showMessage("Port belum terhubung")
                return@setOnClickListener
            }
            val data = etInputData.text.toString()
            lifecycleScope.launch {
                serialAccess.sendDataText(data)
                    .onSuccess { showMessage("Kirim berhasil") }
                    .onFailure { showMessage(it.message ?: "Kirim gagal") }
            }
        }

        setupBaudRateSpinner(binding.SpinnerBaudRateCOMA)
        setupPortSpinner(binding.spinnerPortList)

        val toggleButtonCOMA: ToggleButton = binding.toggleButtonCOMA
        toggleButtonCOMA.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                connectUsingAccess(binding.spinnerPortList, binding.SpinnerBaudRateCOMA, toggleButtonCOMA)
            } else {
                isConnected = false
                serialAccess.disconnect()
            }
        }
    }

    private fun setupBaudRateSpinner(spinner: Spinner) {
        val labels = BaudRate.entries.map { it.bps.toString() }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.adapter = adapter
        val defaultIndex = BaudRate.entries.indexOf(BaudRate.B115200).coerceAtLeast(0)
        val savedIdx = spinnerPrefs.getInt(KEY_BAUD_IDX, defaultIndex).coerceIn(0, adapter.count - 1)
        spinner.setSelection(savedIdx)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                spinnerPrefs.edit().putInt(KEY_BAUD_IDX, position).apply()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupPortSpinner(spinner: Spinner) {
        val items = mutableListOf("Pilih port…")
        portAdapter = HintAdapter(this, android.R.layout.simple_spinner_item, items).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.adapter = portAdapter
        spinner.setSelection(0)
        spinner.isEnabled = false

        lifecycleScope.launch {
            val ports = serialAccess.getListPort()
            val finalList = buildList {
                add("Pilih port…")
                addAll(ports.filter { it.isNotBlank() }.distinct())
            }
            portAdapter.clear()
            portAdapter.addAll(finalList)
            spinner.isEnabled = finalList.size > 1

            val savedPort = spinnerPrefs.getString(KEY_PORT_NAME, null)
            val idx = if (savedPort != null) portAdapter.getPosition(savedPort) else 0
            spinner.setSelection(if (idx >= 0) idx else 0)

            spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (position > 0) {
                        portAdapter.getItem(position)?.let {
                            spinnerPrefs.edit().putString(KEY_PORT_NAME, it).apply()
                        }
                    }
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
    }

    private fun connectUsingAccess(spinnerPort: Spinner, spinnerBaudRate: Spinner, toggle: ToggleButton) {
        val manualInput = etManualPortName.text.toString().trim()

        if (!isDockModel && manualInput.isEmpty() && spinnerPort.selectedItemPosition <= 0) {
            showMessage("Pilih port terlebih dahulu")
            toggle.isChecked = false
            return
        }

        lifecycleScope.launch {
            val selectedName: String? = when {
                isDockModel -> serialAccess.getSerialDeviceTtyUSB()
                manualInput.isNotEmpty() -> manualInput
                else -> spinnerPort.selectedItem.toString()
            }
            if (selectedName.isNullOrBlank() || selectedName == "Pilih port…") {
                toggle.isChecked = false
                showMessage("Port tidak ditemukan")
                return@launch
            }

            val baud = BaudRate.entries.getOrElse(spinnerBaudRate.selectedItemPosition) { BaudRate.B115200 }
            serialAccess.connect(selectedName, baud, Parity.NONE)
                .onSuccess {
                    isConnected = true
                    showMessage("Terhubung ke $selectedName @ ${baud.bps}")
                }
                .onFailure {
                    toggle.isChecked = false
                    showMessage(it.message ?: "Gagal terhubung")
                }
        }
    }

    override fun onPause() {
        saveAssistData(assistData)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        assistData = getAssistData()
        displayAssistData(assistData)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isConnected = false
        serialAccess.disconnect()
    }

    private fun displayAssistData(data: AssistBean) {
        etInputData.setText(data.getSendA())
        etTimeSendData.setText(data.sTimeA)
    }

    private fun saveAssistData(data: AssistBean) {
        data.sTimeA = etTimeSendData.text.toString()
        data.isTxt = true
        data.sendTxtA = etInputData.text.toString()

        val sp: SharedPreferences = getSharedPreferences(sFileName, MODE_PRIVATE)
        try {
            val baos = ByteArrayOutputStream()
            ObjectOutputStream(baos).use { oos ->
                oos.writeObject(data)
                val sBase64 = String(Base64.encode(baos.toByteArray(), 0))
                sp.edit().putString(sLineName, sBase64).apply()
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun getAssistData(): AssistBean {
        val sp: SharedPreferences = getSharedPreferences(sFileName, MODE_PRIVATE)
        var data = AssistBean()
        try {
            val personBase64: String = sp.getString(sLineName, "") ?: ""
            val base64Bytes = Base64.decode(personBase64.toByteArray(), 0)
            ByteArrayInputStream(base64Bytes).use { bais ->
                ObjectInputStream(bais).use { ois ->
                    data = ois.readObject() as AssistBean
                    return data
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return data
    }

    override fun onDestroy() {
        serialAccess.disconnect()
        super.onDestroy()
    }

    // Optional: READ_PHONE_STATE is only needed for Build.getSerial().
    // private fun requestPhonePermissionThenLoadSerial() {
    //     val granted = ContextCompat.checkSelfPermission(
    //         this,
    //         Manifest.permission.READ_PHONE_STATE,
    //     ) == PackageManager.PERMISSION_GRANTED
    //     if (granted) {
    //         loadHardwareSerial()
    //     } else {
    //         loadHardwareSerial()
    //         phonePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
    //     }
    // }

    private fun loadHardwareSerial() {
        binding.tvSerialNumber.setText(R.string.hardware_serial_loading)
        binding.tvSerialSource.text = ""
        binding.btnCopySerial.isEnabled = false
        lifecycleScope.launch {
            val info = deviceInfo.getHardwareSerialNumber(applicationContext)
            displayHardwareSerial(info)
        }
    }

    private fun displayHardwareSerial(info: HardwareSerialInfo?) {
        hardwareSerial = info
        if (info == null) {
            binding.tvSerialNumber.setText(R.string.hardware_serial_empty)
            binding.tvSerialSource.text = ""
            binding.btnCopySerial.isEnabled = false
            return
        }
        binding.tvSerialNumber.text = info.value
        binding.tvSerialSource.text = getString(R.string.hardware_serial_source, info.source.name)
        binding.btnCopySerial.isEnabled = true
    }

    private fun copyHardwareSerial() {
        val serial = hardwareSerial?.value
        if (serial.isNullOrBlank()) {
            showMessage(getString(R.string.hardware_serial_empty))
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("hardware_serial", serial))
        showMessage(getString(R.string.hardware_serial_copied))
    }

    private fun showMessage(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val PREFS_SPINNER = "spinner_prefs"
        private const val KEY_BAUD_IDX = "baud_idx"
        private const val KEY_PORT_NAME = "port_name"
        private const val sFileName = "ComAssistant"
        private const val sLineName = "AssistData"
    }
}
