# Camera Streaming

## MJPEG server (Receptor mode only)
- `CameraStreamingService` is a foreground service, port 8080
- Frames injected via `CameraStreamingService.postFrame(byte[] jpegData)` (static method)
- MJPEG boundary: `--frameboundary`

## Frame capture pipeline
`ControlFragment` (Receptor mode):
```
ImageAnalysis.Analyzer → ImageProxy (YUV_420_888)
  → manual NV21 conversion (y/u/v planes)
  → YuvImage.compressToJpeg(quality=50)
  → CameraStreamingService.postFrame(jpegData)
```

## MJPEG client
- `StreamClient.java` connects to HTTP MJPEG URL, parses `--frame` boundary
- StreamClientViewModel exposes `LiveData<Bitmap> currentFrame` + `LiveData<Boolean> isConnected`
- In Control mode, ControlFragment observes `currentFrame` and renders in `ImageView#remote_stream_view`
