package com.example.webrtc

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject

private const val TAG = "PeerJsWebRtcBridge"

interface PeerJsBridgeListener {
    fun onPeerReady(peerId: String)
    fun onOutgoingCallStarted(targetPeerId: String)
    fun onIncomingCall(remotePeerId: String)
    fun onCallConnected(remotePeerId: String)
    fun onCallEnded(reason: String)
    fun onRemoteTranscript(speaker: String, text: String)
    fun onMuteStateChanged(isMuted: Boolean)
    fun onPeerError(message: String)
}

/**
 * Controller bridging Kotlin/Compose actions to the embedded PeerJS WebRTC audio/data WebView.
 */
class PeerJsCallController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var isPageLoaded = false
    private val pendingScripts = mutableListOf<String>()

    var listener: PeerJsBridgeListener? = null

    internal fun attachWebView(view: WebView) {
        webView = view
    }

    internal fun onBridgeReady() {
        mainHandler.post {
            isPageLoaded = true
            val queued = pendingScripts.toList()
            pendingScripts.clear()
            queued.forEach { runJs(it) }
        }
    }

    internal fun detachWebView() {
        mainHandler.post {
            runCatching {
                webView?.evaluateJavascript("window.vkLeaveRoom && window.vkLeaveRoom();", null)
                webView?.destroy()
            }
            webView = null
            isPageLoaded = false
            pendingScripts.clear()
        }
    }

    fun joinRole(peerId: String) {
        val escaped = JSONObject.quote(peerId)
        runJs("window.vkJoinRole($escaped);")
    }

    fun startCall(targetPeerId: String) {
        val escaped = JSONObject.quote(targetPeerId)
        runJs("window.vkStartCall($escaped);")
    }

    fun acceptIncomingCall() {
        runJs("window.vkAcceptIncomingCall();")
    }

    fun declineIncomingCall() {
        runJs("window.vkDeclineIncomingCall();")
    }

    fun setMuted(muted: Boolean) {
        runJs("window.vkSetMuted($muted);")
    }

    fun hangUp() {
        runJs("window.vkHangUp();")
    }

    fun leaveRoom() {
        runJs("window.vkLeaveRoom();")
    }

    fun sendTranscriptLine(speaker: String, text: String) {
        val sp = JSONObject.quote(speaker)
        val tx = JSONObject.quote(text)
        runJs("window.vkSendTranscript($sp, $tx);")
    }

    private fun runJs(script: String) {
        mainHandler.post {
            val view = webView
            if (view == null || !isPageLoaded) {
                pendingScripts.add(script)
            } else {
                runCatching {
                    view.evaluateJavascript(script, null)
                }.onFailure { err ->
                    Log.e(TAG, "evaluateJavascript failed", err)
                }
            }
        }
    }

    @Suppress("unused")
    internal inner class JsBridgeCallbacks {
        @JavascriptInterface
        fun onPeerOpen(peerId: String) {
            mainHandler.post { listener?.onPeerReady(peerId) }
        }

        @JavascriptInterface
        fun onCalling(targetPeerId: String) {
            mainHandler.post { listener?.onOutgoingCallStarted(targetPeerId) }
        }

        @JavascriptInterface
        fun onIncoming(remotePeerId: String) {
            mainHandler.post { listener?.onIncomingCall(remotePeerId) }
        }

        @JavascriptInterface
        fun onConnected(remotePeerId: String) {
            mainHandler.post { listener?.onCallConnected(remotePeerId) }
        }

        @JavascriptInterface
        fun onEnded(reason: String) {
            mainHandler.post { listener?.onCallEnded(reason) }
        }

        @JavascriptInterface
        fun onTranscript(speaker: String, text: String) {
            mainHandler.post { listener?.onRemoteTranscript(speaker, text) }
        }

        @JavascriptInterface
        fun onMuteChanged(muted: Boolean) {
            mainHandler.post { listener?.onMuteStateChanged(muted) }
        }

        @JavascriptInterface
        fun onError(message: String) {
            mainHandler.post { listener?.onPeerError(message) }
        }
    }
}

/**
 * Headless 1x1dp WebView host that provides real PeerJS WebRTC P2P audio calling & DataChannel
 * signaling using getUserMedia + <audio autoplay playsinline> with zero custom backend.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PeerJsWebRtcHost(
    controller: PeerJsCallController,
    modifier: Modifier = Modifier
) {
    val jsInterface = remember(controller) { controller.JsBridgeCallbacks() }

    DisposableEffect(controller) {
        onDispose {
            controller.detachWebView()
        }
    }

    AndroidView(
        modifier = modifier.size(1.dp),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(1, 1)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    allowContentAccess = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }
                addJavascriptInterface(jsInterface, "AndroidPeerBridge")

                webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: PermissionRequest?) {
                        if (request == null) return
                        Handler(Looper.getMainLooper()).post {
                            runCatching {
                                request.grant(request.resources)
                            }.onFailure { err ->
                                Log.e(TAG, "WebView audio permission grant failed", err)
                                request.deny()
                            }
                        }
                    }

                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        if (consoleMessage != null) {
                            Log.d(TAG, "PeerJS[${consoleMessage.messageLevel()}]: ${consoleMessage.message()}")
                        }
                        return true
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        controller.onBridgeReady()
                    }
                }

                controller.attachWebView(this)
                loadDataWithBaseURL(
                    "https://vaanikavach-webrtc.local/",
                    PEERJS_HTML,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        }
    )
}

private const val PEERJS_HTML = """
<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <script src="https://unpkg.com/peerjs@1.5.4/dist/peerjs.min.js"
          onerror="loadFallbackPeerJs()"></script>
  <script>
    function loadFallbackPeerJs() {
      var s = document.createElement('script');
      s.src = 'https://cdn.jsdelivr.net/npm/peerjs@1.5.4/dist/peerjs.min.js';
      document.head.appendChild(s);
    }
  </script>
</head>
<body>
  <audio id="remoteAudio" autoplay playsinline></audio>
  <script>
    (function() {
      var peer = null;
      var activeCall = null;
      var pendingIncomingCall = null;
      var dataConn = null;
      var localStream = null;
      var myPeerId = null;

      function notify(method) {
        try {
          if (window.AndroidPeerBridge && typeof window.AndroidPeerBridge[method] === 'function') {
            var args = Array.prototype.slice.call(arguments, 1);
            window.AndroidPeerBridge[method].apply(window.AndroidPeerBridge, args);
          }
        } catch (e) {
          console.error('Bridge notify error:', e);
        }
      }

      function stopLocalMedia() {
        if (localStream) {
          try {
            localStream.getTracks().forEach(function(t) { t.stop(); });
          } catch (e) {}
          localStream = null;
        }
        var audioEl = document.getElementById('remoteAudio');
        if (audioEl) {
          audioEl.srcObject = null;
        }
      }

      function acquireMicStream() {
        if (localStream) {
          var liveTracks = localStream.getAudioTracks().filter(function(t) { return t.readyState === 'live'; });
          if (liveTracks.length > 0) {
            return Promise.resolve(localStream);
          }
        }
        if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
          return Promise.reject(new Error('WebRTC microphone capture is not supported on this WebView.'));
        }
        return navigator.mediaDevices.getUserMedia({
          audio: {
            echoCancellation: true,
            noiseSuppression: true,
            autoGainControl: true
          },
          video: false
        }).then(function(stream) {
          localStream = stream;
          return stream;
        });
      }

      function attachDataChannel(conn) {
        if (!conn) return;
        dataConn = conn;
        conn.on('data', function(payload) {
          try {
            var data = typeof payload === 'string' ? JSON.parse(payload) : payload;
            if (data && data.type === 'transcript' && data.text) {
              notify('onTranscript', data.speaker || 'remote', data.text);
            } else if (data && data.type === 'declined') {
              cleanupCall('Call declined by receiver.');
            } else if (data && data.type === 'hangup') {
              cleanupCall('Remote caller ended the call.');
            }
          } catch (e) {
            console.warn('Data parse error', e);
          }
        });
        conn.on('close', function() {
          if (dataConn === conn) dataConn = null;
        });
      }

      function wireCallEvents(call) {
        activeCall = call;
        call.on('stream', function(remoteStream) {
          var audioEl = document.getElementById('remoteAudio');
          if (audioEl) {
            audioEl.srcObject = remoteStream;
            var playPromise = audioEl.play();
            if (playPromise && typeof playPromise.catch === 'function') {
              playPromise.catch(function(err) { console.warn('Audio play warning:', err); });
            }
          }
          notify('onConnected', call.peer || '');
        });

        call.on('close', function() {
          cleanupCall('Call Ended');
        });

        call.on('error', function(err) {
          console.error('Call error:', err);
          var msg = (err && err.message) ? err.message : 'WebRTC call connection error.';
          notify('onError', msg);
          cleanupCall('Call Ended');
        });
      }

      function cleanupCall(reason) {
        if (activeCall) {
          try { activeCall.close(); } catch (e) {}
          activeCall = null;
        }
        if (pendingIncomingCall) {
          try { pendingIncomingCall.close(); } catch (e) {}
          pendingIncomingCall = null;
        }
        stopLocalMedia();
        notify('onMuteChanged', false);
        notify('onEnded', reason || 'Call Ended');
      }

      function ensurePeerJsLoaded(callback) {
        if (typeof Peer !== 'undefined') {
          callback();
          return;
        }
        var attempts = 0;
        var timer = setInterval(function() {
          attempts++;
          if (typeof Peer !== 'undefined') {
            clearInterval(timer);
            callback();
          } else if (attempts > 30) {
            clearInterval(timer);
            notify('onError', 'Could not load PeerJS signaling library. Check internet connection and retry.');
          }
        }, 250);
      }

      window.vkJoinRole = function(peerId) {
        ensurePeerJsLoaded(function() {
          window.vkLeaveRoom(true);
          myPeerId = peerId;
          try {
            peer = new Peer(peerId, {
              debug: 1,
              config: {
                iceServers: [
                  { urls: 'stun:stun.l.google.com:19302' },
                  { urls: 'stun:stun1.l.google.com:19302' },
                  { urls: 'stun:global.stun.twilio.com:3478' }
                ]
              }
            });

            peer.on('open', function(id) {
              notify('onPeerOpen', id);
            });

            peer.on('connection', function(conn) {
              attachDataChannel(conn);
            });

            peer.on('call', function(incomingCall) {
              pendingIncomingCall = incomingCall;
              notify('onIncoming', incomingCall.peer || 'caller-1');
            });

            peer.on('error', function(err) {
              var type = (err && err.type) ? err.type : '';
              if (type === 'peer-unavailable') {
                notify('onError', 'The other phone has not joined yet. Open the app on Phone 2 and tap "Join as caller-2 (Receiver)" first.');
                cleanupCall('Receiver offline');
              } else if (type === 'unavailable-id') {
                notify('onError', 'Peer ID "' + peerId + '" is already in use on another device. Pick the other role or leave on the other phone.');
              } else if (type === 'network' || type === 'server-error' || type === 'socket-error') {
                notify('onError', 'Signaling server connection error. Verify internet connectivity and tap Join again.');
              } else {
                notify('onError', (err && err.message) ? err.message : ('PeerJS error: ' + type));
              }
            });

            peer.on('disconnected', function() {
              if (peer && !peer.destroyed) {
                try { peer.reconnect(); } catch (e) {}
              }
            });
          } catch (e) {
            notify('onError', 'Failed to initialize PeerJS: ' + e.message);
          }
        });
      };

      window.vkStartCall = function(targetPeerId) {
        if (!peer || peer.destroyed) {
          notify('onError', 'Join as caller-1 first before placing a call.');
          return;
        }
        notify('onCalling', targetPeerId);
        acquireMicStream().then(function(stream) {
          try {
            var conn = peer.connect(targetPeerId, { reliable: true });
            attachDataChannel(conn);
          } catch (e) {}
          var call = peer.call(targetPeerId, stream);
          if (!call) {
            notify('onError', 'Unable to initiate WebRTC call to ' + targetPeerId + '.');
            return;
          }
          wireCallEvents(call);
        }).catch(function(err) {
          var msg = (err && err.name === 'NotAllowedError')
            ? 'Microphone permission was denied. Enable mic permission to make a WebRTC call.'
            : ('Microphone error: ' + ((err && err.message) ? err.message : 'unavailable'));
          notify('onError', msg);
          notify('onEnded', 'Mic unavailable');
        });
      };

      window.vkAcceptIncomingCall = function() {
        if (!pendingIncomingCall) {
          notify('onError', 'No incoming call to answer.');
          return;
        }
        var callToAnswer = pendingIncomingCall;
        pendingIncomingCall = null;
        acquireMicStream().then(function(stream) {
          callToAnswer.answer(stream);
          wireCallEvents(callToAnswer);
          notify('onConnected', callToAnswer.peer || 'caller-1');
        }).catch(function(err) {
          var msg = (err && err.name === 'NotAllowedError')
            ? 'Microphone permission denied. Grant mic permission to answer the call.'
            : ('Could not access microphone: ' + ((err && err.message) ? err.message : 'unavailable'));
          notify('onError', msg);
          try { callToAnswer.close(); } catch (e) {}
          notify('onEnded', 'Mic unavailable');
        });
      };

      window.vkDeclineIncomingCall = function() {
        if (dataConn && dataConn.open) {
          try { dataConn.send(JSON.stringify({ type: 'declined' })); } catch (e) {}
        }
        if (pendingIncomingCall) {
          try { pendingIncomingCall.close(); } catch (e) {}
          pendingIncomingCall = null;
        }
        notify('onEnded', 'Call declined');
      };

      window.vkSetMuted = function(muted) {
        if (localStream) {
          localStream.getAudioTracks().forEach(function(track) {
            track.enabled = !muted;
          });
        }
        notify('onMuteChanged', !!muted);
      };

      window.vkHangUp = function() {
        if (dataConn && dataConn.open) {
          try { dataConn.send(JSON.stringify({ type: 'hangup' })); } catch (e) {}
        }
        cleanupCall('Call Ended');
      };

      window.vkSendTranscript = function(speaker, text) {
        if (dataConn && dataConn.open && text) {
          try {
            dataConn.send(JSON.stringify({
              type: 'transcript',
              speaker: speaker,
              text: text
            }));
          } catch (e) {}
        }
      };

      window.vkLeaveRoom = function(silent) {
        if (activeCall) {
          try { activeCall.close(); } catch (e) {}
          activeCall = null;
        }
        if (pendingIncomingCall) {
          try { pendingIncomingCall.close(); } catch (e) {}
          pendingIncomingCall = null;
        }
        if (dataConn) {
          try { dataConn.close(); } catch (e) {}
          dataConn = null;
        }
        stopLocalMedia();
        if (peer) {
          try { peer.destroy(); } catch (e) {}
          peer = null;
        }
        if (!silent) {
          notify('onEnded', 'Left call room');
        }
      };
    })();
  </script>
</body>
</html>
"""
