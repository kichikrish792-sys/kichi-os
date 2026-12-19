KICHI OS V1 — setup & honest report
====================================
DEPLOY: indha zip-la index.html root-la irukku. Netlify-la pudhu site / existing site-ku deploy pannunga. HTTPS thevai (camera/mic-ku).
USE: Chrome-la open -> Start AR Passthrough -> camera Allow -> phone landscape VR box. Kai: dock-la Kai press, kaiya rear camera munnadi kaatunga, pinch=select. Gaze: thalai move + 2s paarunga. Voice: mic press, Tanglish pesunga.

WORKING (code + audit-la check): 58 apps menu/search/categories, floating windows drag/resize/min/max/close, Kichi Store search/fav/add web app, Seetha AI chat+voice commands, calculator/clock/notes download/browser try-embed, gallery/files/PDF local, voice recorder, hand cricket/pen clash/car racing, settings (blur OFF default, eye spacing, lens approx, distance 0.5-3m, dwell, graphics, battery saver, environments), device check real APIs, gamepad polling, gaze dwell, dual-eye clone, emergency exit, safety warning.
PARTIAL / PHONE TEST THEVAI: rear camera passthrough, MediaPipe kai skeleton/pinch (internet thevai, audit-la CDN block), WebXR (device support poruthu), voice recognition (Chrome), screen recorder (phone support kuraiyum), external apps embed (sites block pannum, external tab dhaan honest vazhi).
UNSUPPORTED (poi illa): native Android/iOS apps web-kulla run/install panna mudiyadhu; true positional world-lock phone camera-la illa (head-follow dhaan); settings/notes indha session mattum (download panni save pannunga).
NATIVE PLAN: true world-lock + native apps venumna Android app (ARCore + MediaPipe native + accessibility/launcher) thevai — adhu separate build.
