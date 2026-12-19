# Keep Firestore data models annotated with @Keep
-keepattributes Signature, *Annotation*
-keep class com.example.data.model.** { *; }

# Keep DantSu ESC/POS printer library classes
-keep class com.dantsu.escposprinter.** { *; }
