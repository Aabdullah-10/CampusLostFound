# ProGuard rules for Campus Lost & Found app.
# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags recorded
# in /Users/.../build/intermediates/proguard-rules/debug/aapt_rules.txt

# Keep names of classes/members referenced in layouts (ViewBinding, onClick attributes).
-keepclassmembers class * {
    @android.widget.* <methods>;
}
