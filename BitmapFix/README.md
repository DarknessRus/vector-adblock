# BitmapFix 1.1.3

Modern LibXposed module.

## Manual app selection

This build has no automatic application list and intentionally contains no scope.list. It declares staticScope=false so the user can choose target apps manually in the Vector module Scope screen. The framework injects the module only into apps selected there.

## Fix

Hooks MediaMetadata.Builder.putBitmap(String, Bitmap) and converts non-ARGB_8888 bitmaps to immutable ARGB_8888 copies. If conversion fails, the original bitmap is passed through unchanged.

## Build

GitHub Actions workflow: .github/workflows/bitmapfix-build.yml
Output: app/build/outputs/apk/debug/app-debug.apk
