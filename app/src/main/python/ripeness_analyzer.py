import numpy as np
from PIL import Image, ImageOps
import json
import os
import tempfile

def analyze_banana(image_path: str, ref_brightness: float = 240.0) -> str:
    """
    Analyzes banana ripeness using NumPy color thresholds and white-reference brightness calibration.
    """
    try:
        if not image_path or not os.path.exists(image_path):
            return json.dumps({"success": False, "error": "Image file not found."})

        if ref_brightness < 50.0 or ref_brightness > 255.0:
            return json.dumps({
                "success": False,
                "error": "Reference brightness must be between 50 and 255 (8-bit luminance units)."
            })

        img = Image.open(image_path)
        img = ImageOps.exif_transpose(img).convert("RGB")
        img = img.resize((300, 300))
        arr = np.array(img, dtype=np.float32)

        # 1. Reference-based brightness calibration (top 10% strip as white reference background)
        ref_patch = arr[0:30, :, :]
        measured_ref = float(np.mean(ref_patch))
        scale_factor = ref_brightness / max(measured_ref, 40.0)
        scale_factor = float(np.clip(scale_factor, 0.6, 1.6))

        calibrated_arr = np.clip(arr * scale_factor, 0, 255)
        R = calibrated_arr[:, :, 0]
        G = calibrated_arr[:, :, 1]
        B = calibrated_arr[:, :, 2]

        # 2. Foreground segmentation mask (separating banana from bright/white background)
        brightness = (R + G + B) / 3.0
        saturation = np.max(calibrated_arr, axis=2) - np.min(calibrated_arr, axis=2)
        banana_mask = (brightness < 235) & ((saturation > 22) | (brightness < 115))
        total_banana_pixels = int(np.sum(banana_mask))

        if total_banana_pixels < 500:
            return json.dumps({
                "success": False,
                "error": "No banana detected clearly. Place the banana on a light/white surface and retry."
            })

        # 3. Ripeness color masks (Green = Unripe, Yellow = Ripe, Brown = Overripe)
        green_mask = banana_mask & (G > R + 6) & (G > B + 18) & (brightness >= 70)
        yellow_mask = banana_mask & (R >= G - 6) & (R > 115) & (G > 95) & (B < 115) & (brightness >= 80)
        brown_mask = banana_mask & (brightness < 85) & (~green_mask)

        green_count = int(np.sum(green_mask))
        yellow_count = int(np.sum(yellow_mask))
        brown_count = int(np.sum(brown_mask))

        classified_total = green_count + yellow_count + brown_count
        if classified_total == 0:
            classified_total = total_banana_pixels

        green_pct = round((green_count / classified_total) * 100.0, 1)
        yellow_pct = round((yellow_count / classified_total) * 100.0, 1)
        brown_pct = round((brown_count / classified_total) * 100.0, 1)

        if green_pct >= 50.0:
            stage = "Unripe (Green)"
        elif brown_pct >= 40.0:
            stage = "Overripe (Brown)"
        elif yellow_pct >= 45.0:
            stage = "Ripe (Yellow)"
        else:
            stage = "Semi-Ripe (Turning)"

        return json.dumps({
            "success": True,
            "stage": stage,
            "green_pct": green_pct,
            "yellow_pct": yellow_pct,
            "brown_pct": brown_pct,
            "calibration_factor": round(scale_factor, 2),
            "measured_ref": round(measured_ref, 1),
            "pixel_count": total_banana_pixels
        })

    except Exception as e:
        return json.dumps({"success": False, "error": f"Analysis error: {str(e)}"})


def run_automated_tests() -> str:
    """
    Automated Python tests covering success and failure cases (Skill 11).
    """
    logs = []
    passed = 0
    total = 4

    tmp_dir = tempfile.gettempdir()
    tmp_y = os.path.join(tmp_dir, "test_yellow_banana.png")
    tmp_g = os.path.join(tmp_dir, "test_green_banana.png")

    try:
        # Test 1: Synthetic Yellow Ripe Banana (Success Case)
        img_y = np.ones((300, 300, 3), dtype=np.uint8) * 245
        img_y[80:220, 80:220] = [235, 210, 25]
        Image.fromarray(img_y).save(tmp_y)
        r1 = json.loads(analyze_banana(tmp_y, 245.0))
        if r1.get("success") and r1.get("stage") == "Ripe (Yellow)":
            passed += 1
            logs.append(f"PASS [Test 1 - Ripe Yellow]: {r1['yellow_pct']}% yellow detected.")
        else:
            logs.append(f"FAIL [Test 1]: {r1}")

        # Test 2: Synthetic Green Unripe Banana (Success Case)
        img_g = np.ones((300, 300, 3), dtype=np.uint8) * 240
        img_g[80:220, 80:220] = [70, 175, 50]
        Image.fromarray(img_g).save(tmp_g)
        r2 = json.loads(analyze_banana(tmp_g, 240.0))
        if r2.get("success") and r2.get("stage") == "Unripe (Green)":
            passed += 1
            logs.append(f"PASS [Test 2 - Unripe Green]: {r2['green_pct']}% green detected.")
        else:
            logs.append(f"FAIL [Test 2]: {r2}")

        # Test 3: Missing Image Path (Expected Failure Case)
        r3 = json.loads(analyze_banana("/non/existent/banana.jpg", 240.0))
        if not r3.get("success"):
            passed += 1
            logs.append("PASS [Test 3 - Missing File]: Safely rejected missing file.")
        else:
            logs.append("FAIL [Test 3]: Should fail on missing file.")

        # Test 4: Invalid Reference Value (Expected Failure Case)
        r4 = json.loads(analyze_banana(tmp_y, -5.0))
        if not r4.get("success"):
            passed += 1
            logs.append("PASS [Test 4 - Invalid Calibration Unit]: Safely rejected negative reference.")
        else:
            logs.append("FAIL [Test 4]: Should fail on invalid reference.")

    finally:
        for p in [tmp_y, tmp_g]:
            if os.path.exists(p):
                os.remove(p)

    return json.dumps({"passed": passed, "total": total, "details": logs})
