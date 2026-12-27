param(
    [string]$OutputPath = "artifacts/SchemaGuard-Codex-Evidence.md"
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$destination = [System.IO.Path]::GetFullPath((Join-Path $root $OutputPath))
$sections = [System.Collections.Generic.List[string]]::new()
$sections.Add("# SchemaGuard — Codex evidence pack")
$sections.Add("Generated UTC: $([DateTime]::UtcNow.ToString('o'))")
$sections.Add((Get-Content (Join-Path $root "docs/CODEX-EVIDENCE.md") -Raw))
$sections.Add("## Session transcripts")
$transcripts = Join-Path $root "docs/evidence-sessions"
if (Test-Path $transcripts) {
    Get-ChildItem $transcripts -Filter "*.md" -File | Where-Object { $_.Name -ne "README.md" } | Sort-Object Name | ForEach-Object {
        $sections.Add("### $($_.Name)")
        $sections.Add((Get-Content $_.FullName -Raw))
    }
}
$sections.Add("## Git commit history")
try {
    $log = & git -C $root log --date=iso-strict --pretty=format:"%h | %ad | %s" 2>$null
    if ($LASTEXITCODE -eq 0) { $sections.Add(($log -join "`n")) }
    else { $sections.Add("Git history unavailable.") }
} catch { $sections.Add("Git history unavailable.") }
$content = $sections -join "`n`n"
$bytes = [System.Text.Encoding]::UTF8.GetByteCount($content)
if ($bytes -gt 10000000) { throw "Evidence exceeds the 10 MB upload limit. Split or shorten transcript attachments before generating." }
[System.IO.Directory]::CreateDirectory([System.IO.Path]::GetDirectoryName($destination)) | Out-Null
[System.IO.File]::WriteAllText($destination, $content, [System.Text.UTF8Encoding]::new($false))
Write-Output "Evidence pack written to $destination ($bytes bytes)"

