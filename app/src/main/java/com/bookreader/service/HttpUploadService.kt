package com.bookreader.service

import android.content.Context
import android.net.wifi.WifiManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.ServerSocket
import java.net.URLDecoder
import javax.inject.Inject
import javax.inject.Singleton

data class UploadState(
    val isRunning: Boolean = false,
    val address: String? = null,
    val port: Int = 8080,
    val progress: Float = 0f,
    val currentFile: String? = null,
    val message: String? = null
)

@Singleton
class HttpUploadService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var serverSocket: ServerSocket? = null
    private val _state = MutableStateFlow(UploadState())
    val state: StateFlow<UploadState> = _state
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val booksDir: File by lazy {
        File(context.filesDir, "books").also { if (!it.exists()) it.mkdirs() }
    }

    fun start() {
        if (_state.value.isRunning) return
        
        serviceScope.launch {
            try {
                serverSocket = ServerSocket(8080)
                val address = getLocalIpAddress()
                _state.value = UploadState(
                    isRunning = true,
                    address = address,
                    port = 8080
                )
                
                while (_state.value.isRunning) {
                    try {
                        val client = serverSocket!!.accept()
                        serviceScope.launch {
                            handleClient(client.getInputStream(), client.getOutputStream())
                        }
                    } catch (e: Exception) {
                        if (_state.value.isRunning) {
                            _state.value = _state.value.copy(message = "Connection error: ${e.message}")
                        }
                    }
                }
            } catch (e: Exception) {
                _state.value = UploadState(message = "Server error: ${e.message}")
            }
        }
    }

    fun stop() {
        _state.value = _state.value.copy(isRunning = false)
        serverSocket?.close()
        serverSocket = null
        serviceScope.cancel()
    }

    private suspend fun handleClient(input: InputStream, output: java.io.OutputStream) {
        withContext(Dispatchers.IO) {
            try {
                val request = input.bufferedReader().readText()
                
                if (request.contains("GET / ")) {
                    sendHtmlPage(output)
                } else if (request.contains("POST /upload")) {
                    handleFileUpload(input, output, request)
                } else if (request.contains("GET /progress")) {
                    sendProgress(output)
                } else {
                    sendNotFound(output)
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = "Handle error: ${e.message}")
            } finally {
                try { output.close() } catch (e: Exception) {}
            }
        }
    }

    private fun sendHtmlPage(output: java.io.OutputStream) {
        val html = ("HTTP/1.1 200 OK\r\n" +
                "Content-Type: text/html; charset=utf-8\r\n" +
                "\r\n" +
                "<!DOCTYPE html>\n" +
                "<html>\n" +
                "<head>\n" +
                "  <meta charset=\"utf-8\">\n" +
                "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n" +
                "  <title>BookReader Upload</title>\n" +
                "  <style>\n" +
                "    * { box-sizing: border-box; margin: 0; padding: 0; }\n" +
                "    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #fafafa; color: #212121; min-height: 100vh; display: flex; justify-content: center; align-items: center; }\n" +
                "    .container { background: white; border-radius: 12px; box-shadow: 0 2px 12px rgba(0,0,0,0.1); padding: 32px; width: 90%; max-width: 480px; }\n" +
                "    h1 { font-size: 24px; margin-bottom: 24px; color: #5C6BC0; }\n" +
                "    .drop-zone { border: 2px dashed #5C6BC0; border-radius: 8px; padding: 48px 24px; text-align: center; transition: all 0.3s; cursor: pointer; }\n" +
                "    .drop-zone:hover, .drop-zone.dragover { background: #EEF0F6; border-color: #3F51B5; }\n" +
                "    .drop-zone p { color: #757575; font-size: 16px; }\n" +
                "    .drop-zone .formats { font-size: 12px; color: #9E9E9E; margin-top: 8px; }\n" +
                "    input[type=file] { display: none; }\n" +
                "    .btn { background: #5C6BC0; color: white; border: none; padding: 12px 24px; border-radius: 6px; font-size: 16px; cursor: pointer; margin-top: 16px; width: 100%; transition: background 0.3s; }\n" +
                "    .btn:hover { background: #3F51B5; }\n" +
                "    .btn:disabled { background: #BDBDBD; cursor: not-allowed; }\n" +
                "    .progress-container { margin-top: 16px; display: none; }\n" +
                "    .progress-container.show { display: block; }\n" +
                "    .progress-bar { height: 8px; background: #E0E0E0; border-radius: 4px; overflow: hidden; }\n" +
                "    .progress-fill { height: 100%; background: #5C6BC0; width: 0%; transition: width 0.3s; }\n" +
                "    .progress-text { margin-top: 8px; font-size: 14px; color: #757575; }\n" +
                "    .message { margin-top: 16px; padding: 12px; border-radius: 6px; display: none; }\n" +
                "    .message.success { background: #E8F5E9; color: #2E7D32; display: block; }\n" +
                "    .message.error { background: #FFEBEE; color: #C62828; display: block; }\n" +
                "  </style>\n" +
                "</head>\n" +
                "<body>\n" +
                "  <div class=\"container\">\n" +
                "    <h1>BookReader</h1>\n" +
                "    <div class=\"drop-zone\" id=\"dropZone\">\n" +
                "      <p>Drag and drop files here</p>\n" +
                "      <p>or click to select</p>\n" +
                "      <p class=\"formats\">EPUB, TXT, PDF, MOBI, AZW3, DJVU, PDG, CAJ</p>\n" +
                "    </div>\n" +
                "    <input type=\"file\" id=\"fileInput\" multiple accept=\".epub,.txt,.pdf,.mobi,.azw3,.djvu,.pdg,.caj\">\n" +
                "    <button class=\"btn\" id=\"uploadBtn\" disabled>Upload</button>\n" +
                "    <div class=\"progress-container\" id=\"progressContainer\">\n" +
                "      <div class=\"progress-bar\"><div class=\"progress-fill\" id=\"progressFill\"></div></div>\n" +
                "      <p class=\"progress-text\" id=\"progressText\">Uploading...</p>\n" +
                "    </div>\n" +
                "    <div class=\"message\" id=\"message\"></div>\n" +
                "  </div>\n" +
                "  <script>\n" +
                "    const dropZone = document.getElementById('dropZone');\n" +
                "    const fileInput = document.getElementById('fileInput');\n" +
                "    const uploadBtn = document.getElementById('uploadBtn');\n" +
                "    const progressContainer = document.getElementById('progressContainer');\n" +
                "    const progressFill = document.getElementById('progressFill');\n" +
                "    const progressText = document.getElementById('progressText');\n" +
                "    const message = document.getElementById('message');\n" +
                "    let files = [];\n" +
                "    \n" +
                "    dropZone.onclick = () => fileInput.click();\n" +
                "    dropZone.ondragover = (e) => { e.preventDefault(); dropZone.classList.add('dragover'); };\n" +
                "    dropZone.ondragleave = () => dropZone.classList.remove('dragover');\n" +
                "    dropZone.ondrop = (e) => { e.preventDefault(); dropZone.classList.remove('dragover'); files = [...e.dataTransfer.files]; updateUI(); };\n" +
                "    fileInput.onchange = () => { files = [...fileInput.files]; updateUI(); };\n" +
                "    \n" +
                "    function updateUI() {\n" +
                "      uploadBtn.disabled = files.length === 0;\n" +
                "      if (files.length > 0) {\n" +
                "        dropZone.querySelector('p').textContent = files.length + ' file(s) selected';\n" +
                "      } else {\n" +
                "        dropZone.querySelector('p').textContent = 'Drag and drop files here';\n" +
                "      }\n" +
                "    }\n" +
                "    \n" +
                "    uploadBtn.onclick = async () => {\n" +
                "      if (files.length === 0) return;\n" +
                "      uploadBtn.disabled = true;\n" +
                "      progressContainer.classList.add('show');\n" +
                "      message.className = 'message';\n" +
                "      message.style.display = 'none';\n" +
                "      \n" +
                "      for (let i = 0; i < files.length; i++) {\n" +
                "        const file = files[i];\n" +
                "        progressText.textContent = 'Uploading ' + (i + 1) + '/' + files.length + ': ' + file.name;\n" +
                "        \n" +
                "        const formData = new FormData();\n" +
                "        formData.append('file', file);\n" +
                "        \n" +
                "        try {\n" +
                "          const xhr = new XMLHttpRequest();\n" +
                "          await new Promise((resolve, reject) => {\n" +
                "            xhr.upload.onprogress = (e) => {\n" +
                "              if (e.lengthComputable) {\n" +
                "                const percent = ((i + e.loaded / e.total) / files.length) * 100;\n" +
                "                progressFill.style.width = percent + '%';\n" +
                "              }\n" +
                "            };\n" +
                "            xhr.onload = () => { if (xhr.status === 200) resolve(); else reject(new Error(xhr.responseText)); };\n" +
                "            xhr.onerror = () => reject(new Error('Network error'));\n" +
                "            xhr.open('POST', '/upload');\n" +
                "            xhr.send(formData);\n" +
                "          });\n" +
                "        } catch (e) {\n" +
                "          message.textContent = 'Upload failed: ' + e.message;\n" +
                "          message.className = 'message error';\n" +
                "          uploadBtn.disabled = false;\n" +
                "          return;\n" +
                "        }\n" +
                "      }\n" +
                "      \n" +
                "      progressFill.style.width = '100%';\n" +
                "      progressText.textContent = 'Upload complete!';\n" +
                "      message.textContent = 'Files uploaded successfully!';\n" +
                "      message.className = 'message success';\n" +
                "      files = [];\n" +
                "      fileInput.value = '';\n" +
                "      updateUI();\n" +
                "      uploadBtn.disabled = false;\n" +
                "      \n" +
                "      setTimeout(() => {\n" +
                "        progressContainer.classList.remove('show');\n" +
                "      }, 2000);\n" +
                "    };\n" +
                "  </script>\n" +
                "</body>\n" +
                "</html>")
        
        output.write(html.toByteArray())
        output.flush()
    }

    private suspend fun handleFileUpload(input: InputStream, output: java.io.OutputStream, request: String) {
        withContext(Dispatchers.IO) {
            try {
                val boundaryMatch = Regex("boundary=--(\\S+)").find(request)
                if (boundaryMatch == null) {
                    sendError(output, "No boundary found")
                    return@withContext
                }
                val boundary = boundaryMatch.groupValues[1]
                
                val bodyStart = request.indexOf("\r\n\r\n") + 4
                val body = request.substring(bodyStart)
                
                val parts = body.split("--$boundary")
                for (part in parts) {
                    if (!part.contains("Content-Disposition") || !part.contains("filename=")) continue
                    
                    val filenameMatch = Regex("filename=\"([^\"]+)\"").find(part)
                    if (filenameMatch == null) continue
                    val filename = URLDecoder.decode(filenameMatch.groupValues[1], "UTF-8")
                    
                    _state.value = _state.value.copy(currentFile = filename)
                    
                    val file = File(booksDir, "${System.currentTimeMillis()}_$filename")
                    FileOutputStream(file).use { fos ->
                        val contentStart = part.indexOf("\r\n\r\n") + 4
                        if (contentStart > 4) {
                            val content = part.substring(contentStart)
                            fos.write(content.toByteArray())
                        }
                    }
                }
                
                val response = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n\r\n{\"success\":true}"
                output.write(response.toByteArray())
                output.flush()
                
                _state.value = _state.value.copy(
                    progress = 1f,
                    message = "Upload complete"
                )
            } catch (e: Exception) {
                sendError(output, e.message ?: "Upload failed")
            }
        }
    }

    private fun sendProgress(output: java.io.OutputStream) {
        val state = _state.value
        val json = "{\"progress\":${state.progress},\"currentFile\":\"${state.currentFile ?: ""}\"}"
        output.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n\r\n$json").toByteArray())
        output.flush()
    }

    private fun sendError(output: java.io.OutputStream, message: String) {
        output.write(("HTTP/1.1 400 Bad Request\r\nContent-Type: text/plain\r\n\r\n$message").toByteArray())
        output.flush()
    }

    private fun sendNotFound(output: java.io.OutputStream) {
        output.write("HTTP/1.1 404 Not Found\r\nContent-Type: text/plain\r\n\r\nNot Found".toByteArray())
        output.flush()
    }

    private fun getLocalIpAddress(): String {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val ipInt = wifiManager.connectionInfo.ipAddress
        return String.format(
            "%d.%d.%d.%d",
            ipInt and 0xff,
            ipInt shr 8 and 0xff,
            ipInt shr 16 and 0xff,
            ipInt shr 24 and 0xff
        )
    }
}
