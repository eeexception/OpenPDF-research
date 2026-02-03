#!/usr/bin/env python3
"""
Creates a test image with black background for circular clipping demo.
This makes the clipping effect clearly visible on white PDF pages.
"""

from PIL import Image
import os

# Input and output paths
input_image = "src/test/resources/imageTest/ImageTest.png"
output_image = "src/test/resources/imageTest/ImageTest_BlackBG.png"

print(f"Loading image: {input_image}")

# Load the original image
img = Image.open(input_image)

# Convert to RGBA if not already
if img.mode != 'RGBA':
    img = img.convert('RGBA')

print(f"Original image size: {img.size}, mode: {img.mode}")

# Create a new image with black background
black_bg = Image.new('RGBA', img.size, (0, 0, 0, 255))

# Composite the original image over the black background
result = Image.alpha_composite(black_bg, img)

# Convert to RGB (remove alpha channel) for compatibility
result_rgb = result.convert('RGB')

# Save the result
result_rgb.save(output_image, 'PNG')

print(f"✓ Created image with black background: {output_image}")
print(f"✓ Output image size: {result_rgb.size}, mode: {result_rgb.mode}")
print(f"✓ File size: {os.path.getsize(output_image)} bytes")
print("\nThis image can now be used in the demo to clearly show clipping effects.")
