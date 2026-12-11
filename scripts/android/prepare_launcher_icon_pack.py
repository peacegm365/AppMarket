"""Render debug-only launcher and splash derivatives; keep original assets unmodified."""
from pathlib import Path
from argparse import ArgumentParser
from shutil import copyfile
from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageOps

IDS = dict(xiaomi="Xiaomi", vivo="SourceVIVO", oppo="SourceOPPO",
    samsung="SourceSAMSUNG", honor="SourceHONOR", huawei="SourceHUAWEI",
    taptap="SourceTAPTAP", google="GooglePlay", coolapk="SourceCOOLAPK",
    appchina="SourceAPPCHINA", tencent="SourceTENCENT", fdroid="Fdroid",
    aptoide="SourceAPTOIDE", github="SourceGITHUB", lsposed="SourceLSPOSED",
    appstore="AppStore")
parser = ArgumentParser(description=__doc__)
parser.add_argument("--input", type=Path, required=True)
parser.add_argument("--output", type=Path, required=True, help="A new directory (must not already exist)")
args = parser.parse_args()
sources = {name: args.input / (name + ".png") for name in IDS if (args.input / (name + ".png")).is_file()}
if not sources:
    parser.error("No recognized source PNGs")
for p in sources.values():
    with Image.open(p) as im:
        if im.format != "PNG" or abs(im.width-im.height) > 1 or not 48 <= min(im.size) <= max(im.size) <= 4096:
            parser.error(f"Use a square PNG from 48 to 4096 pixels: {p.name}")
        im.verify()
ROOT = args.output / "res"
DPI = ROOT / "drawable-nodpi"
args.output.mkdir(parents=True, exist_ok=False)
for name in ("drawable-nodpi", "drawable", "values"):
    (ROOT / name).mkdir(parents=True)
for key, p in sources.items():
    copyfile(p, DPI / f"grid_source_{key}.png")
N,W=256,1024
RESAMPLE=Image.Resampling.LANCZOS

def points(curve):
    return [tuple(round(W*sum(p[k]*v for p,v in zip(curve,((1-t)**3,3*t*(1-t)**2,3*t*t*(1-t),t**3)))) for k in range(2))
            for t in (i/128 for i in range(129))]

mask=Image.new("L",(W,W))
ImageDraw.Draw(mask).rounded_rectangle((0,0,W-1,W-1),radius=round(.215*W),fill=255)
small_mask=mask.resize((N,N),RESAMPLE)
overlay=Image.new("RGBA",(W,W))
d=ImageDraw.Draw(overlay)
d.polygon(points(((0,.789),(.32,.875),(.63,.695),(1,.783)))+[(W,W),(0,W)],fill="#FFF5DE")
d.polygon(points(((0,.807),(.32,.881),(.63,.718),(1,.802)))+[(W,W),(0,W)],fill="#202339")
font=ImageFont.truetype("DejaVuSans-Bold.ttf",round(.143*W))
d.text((W*.5,W*.882),"Market",font=font,anchor="mm",fill="#FFF5DE")
overlay.putalpha(ImageChops.multiply(overlay.getchannel("A"),mask))
overlay_master=overlay
overlay=overlay_master.resize((N,N),RESAMPLE)
overlay.save(DPI/"ic_grid_market_ribbon.png",optimize=True)

# The drawing is 25% smaller than the previous 136/256 opening tile.
# Compose directly at the final bitmap size instead of upscaling a 136px thumbnail.
SPLASH_CANVAS=768
SPLASH_TILE=306
splash_mask=mask.resize((SPLASH_TILE,SPLASH_TILE),RESAMPLE)
splash_ribbon=overlay_master.resize((SPLASH_TILE,SPLASH_TILE),RESAMPLE)

def splash_container(original, show_badge=False):
    fitted=ImageOps.contain(original,(SPLASH_TILE,SPLASH_TILE),RESAMPLE)
    icon=Image.new("RGBA",(SPLASH_TILE,SPLASH_TILE))
    icon.alpha_composite(fitted,((SPLASH_TILE-fitted.width)//2,(SPLASH_TILE-fitted.height)//2))
    icon.putalpha(ImageChops.multiply(icon.getchannel("A"),splash_mask))
    if show_badge:
        icon.alpha_composite(splash_ribbon)
    frame=Image.new("RGBA",(SPLASH_CANVAS,SPLASH_CANVAS))
    inset=(SPLASH_CANVAS-SPLASH_TILE)//2
    frame.alpha_composite(icon,(inset,inset))
    return frame

for original in sorted(DPI.glob("grid_source_*.png")):
    source=original.stem.removeprefix("grid_source_")
    source_icon=Image.open(original).convert("RGBA")
    fitted=ImageOps.contain(source_icon,(N,N),RESAMPLE)
    main=Image.new("RGBA",(N,N))
    main.alpha_composite(fitted,((N-fitted.width)//2,(N-fitted.height)//2))
    main.putalpha(ImageChops.multiply(main.getchannel("A"),small_mask))
    badged=Image.alpha_composite(main,overlay)
    splash_container(source_icon).save(DPI/f"ic_grid_splash_{source}.png",optimize=True)
    splash_container(source_icon, show_badge=True).save(DPI/f"ic_grid_splash_{source}_badge.png",optimize=True)
    badged.save(DPI/f"ic_grid_source_{source}_badge.png",optimize=True)

ns = "http://schemas.android.com/apk/res/android"
actions = """            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>"""

def alias(key, cls, icon, enabled=False):
    return f"""        <activity-alias android:name="com.app.market.Launcher{key}"
            android:targetActivity="com.app.market.{cls}" android:icon="@drawable/{icon}"
            android:label="@string/app_name" android:exported="true" android:enabled="{str(enabled).lower()}">
{actions}
        </activity-alias>"""

config = "orientation|screenSize|screenLayout|keyboardHidden|mnc|colorMode|density|fontScale|fontWeightAdjustment|keyboard|layoutDirection|locale|mcc|navigation|smallestScreenSize|touchscreen|uiMode"
manifest = [f'<manifest xmlns:android="{ns}">', '    <application>', alias("Default","MainActivity","ic_launcher",True)]
themes = ["<resources>"]
classes = ["package com.app.market", ""]
for source in sources:
    (ROOT / "drawable" / f"ic_grid_source_{source}.xml").write_text(
        f'<bitmap xmlns:android="{ns}" android:src="@drawable/grid_source_{source}" />\n', encoding="utf-8")
    for flavor,badge in (("Trial",""),("Badged","_badge")):
        key = IDS[source] + flavor
        cls = key + "LauncherActivity"
        style = "AppTheme.Starting.Grid" + key
        icon = f"ic_grid_source_{source}{badge}"
        splash = f"ic_grid_splash_{source}{badge}"
        classes.append(f"class {cls} : MainActivity()")
        manifest.append(f"""        <activity android:name="com.app.market.{cls}" android:exported="false"
            android:launchMode="singleTask" android:configChanges="{config}"
            android:icon="@drawable/{icon}" android:theme="@style/{style}"
            android:windowSoftInputMode="adjustResize" />""")
        manifest.append(alias(key, cls, icon))
        themes.append(f"""    <style name="{style}" parent="AppTheme.Starting">
        <item name="windowSplashScreenAnimatedIcon">@drawable/{splash}</item>
    </style>""")
manifest.extend(("    </application>","</manifest>"))
themes.append("</resources>")
activities = args.output / "kotlin/com/app/market/GridSourceLauncherActivities.kt"
activities.parent.mkdir(parents=True)
for path, lines in ((args.output / "AndroidManifest.xml", manifest),
                    (ROOT / "values/grid_source_splash_themes.xml", themes), (activities, classes)):
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
print(f"Prepared {len(sources)} presets in {args.output}")
