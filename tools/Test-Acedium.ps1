param([string]$Acedium = 'work/acedium-0.2.7-beta.jar',
      [Parameter(Mandatory)][string]$Pip, [string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
function Read-Bytecode([string]$jar, [string]$type) {
    $lines = & (Join-Path $JavaHome 'bin/javap.exe') -p -c -s -classpath $jar $type
    if ($LASTEXITCODE) { throw "Cannot inspect $type" }
    return ($lines -join "`n")
}
$pipeline = Read-Bytecode $Acedium 'me.cortex.nvidium.RenderPipeline'
$hook = Read-Bytecode $Pip 'com.shumai.taczpip.mixin.AcediumPipelineMixin'
$backend = Read-Bytecode $Acedium 'me.cortex.nvidium.Nvidium'
if ($backend -notmatch 'public static boolean IS_ENABLED;') { throw 'Missing backend flag' }
$frame = ($pipeline -split 'public void renderFrame\(')[1].Split('void enqueueRegionSort')[0]
$signature = '(Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;DDD)V'
if (!$frame.Contains($signature)) { throw 'Unexpected projection input' }
$barrier = $frame.IndexOf('GL42.glMemoryBarrier:(I)V')
$draw = $frame.IndexOf('PrimaryTerrainRasterizer.raster:(IJ)V')
$visibility = $frame.IndexOf('RegionRasterizer.raster:(I)V')
if ($draw -lt 0 -or $draw -ge $barrier -or $visibility -le $barrier) { throw 'Unexpected visibility pass order' }
function Get-ExitState([string]$code) {
    $pattern = '(?m)(?:int |sipush\s+)(\d+)\s+\d+: invokestatic[^\n]*GL42\.(glDisableClientState|glDepthFunc|glDisable):'
    return ([regex]::Matches($code,$pattern) | ForEach-Object {
        $_.Groups[2].Value + '=' + $_.Groups[1].Value
    }) -join ','
}
$exitState = Get-ExitState $hook
if ($exitState.Split(',').Length -ne 6 -or !(Get-ExitState $frame).EndsWith($exitState)) {
    throw "Pipeline exit mismatch: $exitState"
}
Write-Output "Acedium bytecode: backend flag, projection, primary draw, barrier and GL cleanup passed"
