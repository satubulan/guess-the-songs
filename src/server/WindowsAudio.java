package server;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

/** Memakai transcoder Windows lewat Windows PowerShell bawaan. */
final class WindowsAudio {
    private WindowsAudio() {}

    // Nama file dikirim sebagai data lingkungan, bukan bagian dari perintah.
    private static final String TRANSCODE = """
            $ErrorActionPreference = 'Stop'
            try {
                Add-Type -AssemblyName System.Runtime.WindowsRuntime
                $storage = [Windows.Storage.StorageFile, Windows.Storage, ContentType=WindowsRuntime]
                $result = [Windows.Media.Transcoding.PrepareTranscodeResult, Windows.Media.Transcoding, ContentType=WindowsRuntime]
                $transcoder = [Windows.Media.Transcoding.MediaTranscoder, Windows.Media.Transcoding, ContentType=WindowsRuntime]::new()
                $profile = [Windows.Media.MediaProperties.MediaEncodingProfile, Windows.Media.MediaProperties, ContentType=WindowsRuntime]::CreateMp3([Windows.Media.MediaProperties.AudioEncodingQuality, Windows.Media.MediaProperties, ContentType=WindowsRuntime]::Medium)
                $profile.Audio.SampleRate = 44100
                $profile.Audio.ChannelCount = 2
                $profile.Audio.Bitrate = 160000

                $methods = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
                    $_.Name -eq 'AsTask' -and $_.IsGenericMethodDefinition -and $_.GetParameters().Count -eq 1
                }
                $getResult = $methods | Where-Object { $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' }
                $getProgress = $methods | Where-Object { $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncActionWithProgress`1' }
                function Await-Result($operation, [Type]$type) {
                    $task = $getResult.MakeGenericMethod($type).Invoke($null, @($operation))
                    $task.GetAwaiter().GetResult()
                }
                $inputFile = Await-Result ($storage::GetFileFromPathAsync($env:SONGGUESS_INPUT)) $storage
                $outputFile = Await-Result ($storage::GetFileFromPathAsync($env:SONGGUESS_OUTPUT)) $storage
                $ready = Await-Result ($transcoder.PrepareFileTranscodeAsync($inputFile, $outputFile, $profile)) $result
                if (-not $ready.CanTranscode) { throw ('Format tidak dapat diproses oleh Windows: ' + $ready.FailureReason) }
                $operation = $ready.TranscodeAsync()
                $task = $getProgress.MakeGenericMethod([double]).Invoke($null, @($operation))
                $task.Wait()
                exit 0
            } catch {
                [Console]::Error.WriteLine($_.Exception.GetBaseException().Message)
                exit 1
            }
            """;

    static Process start(File source, Path output) throws IOException {
        Path powershell = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell",
                "v1.0", "powershell.exe");
        ProcessBuilder builder = new ProcessBuilder(powershell.toString(), "-NoLogo", "-NoProfile",
                "-NonInteractive", "-Command", TRANSCODE);
        builder.environment().put("SONGGUESS_INPUT", source.getAbsolutePath());
        builder.environment().put("SONGGUESS_OUTPUT", output.toAbsolutePath().toString());
        return builder.inheritIO().start();
    }
}
