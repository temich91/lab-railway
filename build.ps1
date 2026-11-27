$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force build/classes | Out-Null
& java tools/Build.java railway-mas.jar src build/classes
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [IO.Compression.ZipFile]::Open((Join-Path $PSScriptRoot 'railway-mas.jar'), 'Update')
try {
 @($archive.Entries | Where-Object { $_.FullName -like 'com/railway/*' -and $_.FullName.EndsWith('.class') }) | ForEach-Object { $_.Delete() }

 $base = (Resolve-Path 'build/classes').Path
 Get-ChildItem $base -Recurse -Filter *.class | Where-Object { $_.Name -notlike 'SupervisorAgent*' } | ForEach-Object {
  $entryName = $_.FullName.Substring($base.Length+1).Replace('\','/')
  $old = $archive.GetEntry($entryName)
  if ($null -ne $old) { $old.Delete() }
  [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,$_.FullName,$entryName) | Out-Null
 }
} finally { $archive.Dispose() }
Write-Host 'Built railway-mas.jar'
