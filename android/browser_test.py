from playwright.sync_api import sync_playwright
import pathlib
with sync_playwright() as pw:
 b=pw.chromium.launch(channel='chrome',args=['--no-sandbox','--use-fake-device-for-media-stream','--auto-select-desktop-capture-source=Entire screen','--use-fake-ui-for-media-stream'])
 a,c=b.new_page(),b.new_page()
 for p in [a,c]:
  p.set_default_timeout(10000)
  p.on('pageerror',lambda e:print(e))
  p.goto(pathlib.Path("mirror.html").resolve().as_uri())
 a.evaluate("""() => {
 const canvas=document.createElement('canvas')
 const ctx=canvas.getContext('2d')
 setInterval(()=>ctx.fillRect(0,0,50,50),50)
 navigator.mediaDevices.getDisplayMedia=async()=>canvas.captureStream(15)
 }""")
 a.click('#send')
 for x,y,button in [(a,c,'receive'),(c,a,'finish')]:
  x.wait_for_function('document.querySelector("textarea").value.includes("candidate")')
  y.fill('textarea',x.input_value('textarea'))
  y.click('#'+button)
 c.wait_for_function('document.querySelector("video").videoWidth>0')
 print(c.inner_text("#statusLine"),c.evaluate('video.videoWidth'))
 c.goto(pathlib.Path('xr.html').resolve().as_uri())
 c.wait_for_function('document.querySelector("#note").textContent.includes("Camera")')
 print(c.inner_text('#note'))
