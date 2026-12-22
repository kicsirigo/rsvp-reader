# Keep DataStore & Kotlin metadata safe for R8
-keepattributes *Annotation*

# pdfbox-android optional JPEG2000 image decoder (unused for text extraction)
-dontwarn com.gemalto.jp2.**
