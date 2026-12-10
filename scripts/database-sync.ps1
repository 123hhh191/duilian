Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
[Windows.Forms.Application]::EnableVisualStyles()
$root = Split-Path -Parent $PSScriptRoot
$folder = Join-Path $PSScriptRoot 'database.local'
$snapshot = Join-Path $folder 'current.sql.gz'
$form = New-Object Windows.Forms.Form
$form.Text = '联集 · 数据库同步'
$form.ClientSize = New-Object Drawing.Size(540, 245)
$form.FormBorderStyle = 'FixedDialog'
$form.MaximizeBox = $false
$form.StartPosition = 'CenterScreen'
$form.Font = New-Object Drawing.Font('Microsoft YaHei UI', 10)

function Add-Control($type, $label, $x, $y, $width, $height) {
    $item = New-Object "Windows.Forms.$type"
    $item.Text = $label
    $item.SetBounds($x, $y, $width, $height)
    $form.Controls.Add($item)
    return $item
}
$null = Add-Control Label '数据库名称' 20 20 115 24
$db = Add-Control TextBox 'intelligent_couplet' 140 16 370 32
$null = Add-Control Label '初始化和导入需要新库名。导出使用上面填写的已有库名。' 20 62 500 28
$demo = Add-Control Button '初始化演示数据' 20 103 153 38
$restore = Add-Control Button '选择快照并导入' 183 103 158 38
$export = Add-Control Button '导出当前数据库' 351 103 158 38
$open = Add-Control Button '打开快照文件夹' 20 157 153 35
$status = Add-Control Label '就绪' 20 207 500 29

function Invoke-Sync([string]$action) {
    $name = $db.Text.Trim()
    if ($name -notmatch '^[A-Za-z0-9_]{1,64}$') {
        $status.Text = '库名须为 1 至 64 个字母、数字或下划线。'
        return
    }
    $parameters = @('-d','Ubuntu','--cd',$root,'--exec','bash','scripts/init-db.sh',$action,$name)
    try {
        if ($action -eq 'restore') {
            $picker = New-Object Windows.Forms.OpenFileDialog
            $picker.Filter = 'SQL 压缩快照 (*.sql.gz)|*.sql.gz'
            if (Test-Path -LiteralPath $folder) { $picker.InitialDirectory = $folder }
            try {
                if ($picker.ShowDialog($form) -ne 'OK') { return }
                $file = $picker.FileName
            } finally { $picker.Dispose() }
            $linuxPath = & wsl.exe -d Ubuntu --exec wslpath -a -u $file 2>$null
            if ($LASTEXITCODE -ne 0 -or !$linuxPath) { throw '无法在 WSL 中访问所选快照。' }
            $parameters += $linuxPath.Trim()
        }
        if ($action -eq 'snapshot' -and (Test-Path -LiteralPath $snapshot)) {
            if ([Windows.Forms.MessageBox]::Show($form,'用本次导出替换现有的 current.sql.gz？','导出快照','YesNo','Question') -ne 'Yes') { return }
        }
        $form.UseWaitCursor = $true
        $status.Text = '正在处理，请稍候…'
        $form.Refresh()
        $log = & wsl.exe @parameters 2>&1
        if ($LASTEXITCODE -ne 0) {
            $details = ($log | ForEach-Object { "$_" }) -join "`n"
            if ($details -match 'ERROR 1007') { throw '目标数据库已存在。请更换新库名后重试。' }
            if ($details -match 'Unknown database') { throw '找不到要导出的数据库，请检查库名。' }
            throw '请确认 WSL Ubuntu 和 mysql8 容器正在运行，快照文件完整且可访问。'
        }
        $status.Text = if ($action -eq 'snapshot') { '导出成功，点击「打开快照文件夹」查看。' } else { "已导入数据库 $name。" }
    } catch {
        $status.Text = '操作失败'
        [void][Windows.Forms.MessageBox]::Show($form,$_.Exception.Message,'数据库同步','OK','Error')
    } finally { $form.UseWaitCursor = $false }
}
$demo.Add_Click({ Invoke-Sync 'init' })
$restore.Add_Click({ Invoke-Sync 'restore' })
$export.Add_Click({ Invoke-Sync 'snapshot' })
$open.Add_Click({
    [void][IO.Directory]::CreateDirectory($folder)
    Invoke-Item -LiteralPath $folder
})
[void]$form.ShowDialog()
$form.Dispose()