param(
    [string]$BaseUrl = 'http://localhost:8899'
)

$ErrorActionPreference = 'Stop'
$script:Passed = 0

function Assert-True {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) { throw "断言失败：$Message" }
    $script:Passed++
    Write-Host "  [PASS] $Message"
}

function Invoke-Api {
    param(
        [string]$Method = 'GET',
        [string]$Path,
        [object]$Body = $null,
        [Microsoft.PowerShell.Commands.WebRequestSession]$Session = $null,
        [hashtable]$Form = $null,
        [string]$OutFile = $null
    )
    $params = @{
        Uri = "$BaseUrl$Path"
        Method = $Method
        SkipHttpErrorCheck = $true
        UseBasicParsing = $true
    }
    if ($Session) { $params.WebSession = $Session }
    if ($null -ne $Body) {
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = [System.Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Depth 10 -Compress))
    }
    if ($Form) { $params.Form = $Form }
    if ($OutFile) {
        $params.OutFile = $OutFile
        $params.PassThru = $true
    }
    $resp = Invoke-WebRequest @params
    $json = $null
    if (-not $OutFile -and $resp.Content) {
        try { $json = $resp.Content | ConvertFrom-Json } catch { $json = $null }
    }
    [pscustomobject]@{ Status = [int]$resp.StatusCode; Body = $resp.Content; Json = $json }
}

function Login {
    param([string]$Username, [string]$Password)
    $session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $res = Invoke-Api -Method POST -Path '/api/auth/login' -Body @{ username = $Username; password = $Password } -Session $session
    if ($res.Status -ne 200) { throw "登录失败：$Username -> $($res.Status) $($res.Body)" }
    $session
}

Write-Host "`n== 1. 健康检查与未登录访问 ==" -ForegroundColor Cyan
$health = Invoke-Api -Path '/api/health'
Assert-True ($health.Status -eq 200 -and $health.Json.code -eq 200) '健康检查返回 200'
$anon = Invoke-Api -Path '/api/spaces'
Assert-True ($anon.Status -eq 401) '未登录访问空间列表返回 401'
$meNull = Invoke-Api -Path '/api/auth/me'
Assert-True ($meNull.Status -eq 200 -and $null -eq $meNull.Json.data) '未登录访问 /api/auth/me 返回 200 且 data 为空'

Write-Host "`n== 2. 管理员登录、用户管理 ==" -ForegroundColor Cyan
$adminSession = Login 'admin' 'admin123456'
$me = Invoke-Api -Path '/api/auth/me' -Session $adminSession
Assert-True ($me.Status -eq 200 -and $me.Json.data.username -eq 'admin' -and $me.Json.data.systemRole -eq 'ADMIN') '管理员 /api/auth/me 返回管理员身份'

$suffix = Get-Date -Format 'HHmmss'
$username = "smoke_$suffix"
$password = 'Smoke@123456'
$newPassword = 'Smoke@654321'
$displayName = "冒烟测试$suffix"

$createdUser = Invoke-Api -Method POST -Path '/api/admin/users' -Session $adminSession -Body @{
    username = $username; displayName = $displayName; password = $password; systemRole = 'USER'
}
Assert-True ($createdUser.Status -eq 200 -and $createdUser.Json.data.username -eq $username) '管理员创建普通用户成功'
$userId = [long]$createdUser.Json.data.id

$dupUser = Invoke-Api -Method POST -Path '/api/admin/users' -Session $adminSession -Body @{
    username = $username; displayName = '重复用户'; password = $password; systemRole = 'USER'
}
Assert-True ($dupUser.Status -eq 409) '重复用户名创建返回 409'

$userSession = Login $username $password
$forbiddenAdmin = Invoke-Api -Path '/api/admin/users' -Session $userSession
Assert-True ($forbiddenAdmin.Status -eq 403) '普通成员访问用户管理接口返回 403'

Write-Host "`n== 3. 空间、成员与角色 ==" -ForegroundColor Cyan
$spaceRes = Invoke-Api -Method POST -Path '/api/spaces' -Session $adminSession -Body @{
    name = "冒烟测试空间 $suffix"; description = '接口冒烟脚本创建'
}
Assert-True ($spaceRes.Status -eq 200) '管理员创建空间成功'
$spaceId = [long]$spaceRes.Json.data.id

$addMember = Invoke-Api -Method POST -Path "/api/spaces/$spaceId/members" -Session $adminSession -Body @{
    username = $username; role = 'VIEWER'
}
Assert-True ($addMember.Status -eq 200 -and $addMember.Json.data.role -eq 'VIEWER') '添加只读成员成功'
$memberId = [long]$addMember.Json.data.id

$userSpaces = Invoke-Api -Path '/api/spaces' -Session $userSession
Assert-True ($userSpaces.Status -eq 200 -and ($userSpaces.Json.data | Where-Object { $_.id -eq $spaceId }).Count -eq 1) '成员可在空间列表中看到被授权空间'

# 管理员另建一个不对普通成员开放的私有空间，用于校验搜索隔离
$privateSpace = Invoke-Api -Method POST -Path '/api/spaces' -Session $adminSession -Body @{
    name = "管理员私有空间 $suffix"; description = '仅管理员可见'
}
$privateSpaceId = [long]$privateSpace.Json.data.id
$privateDoc = Invoke-Api -Method POST -Path "/api/spaces/$privateSpaceId/docs" -Session $adminSession -Body @{}
$privateDocId = [long]$privateDoc.Json.data.id
$privateKeyword = "SECRET$suffix"
$null = Invoke-Api -Method PUT -Path "/api/docs/$privateDocId" -Session $adminSession -Body @{
    title = "私有方案 $suffix"; content = "仅管理员可见 $privateKeyword"; version = 1
}

Write-Host "`n== 4. 文档树、乐观锁与版本 ==" -ForegroundColor Cyan
$docA = Invoke-Api -Method POST -Path "/api/spaces/$spaceId/docs" -Session $adminSession -Body @{}
Assert-True ($docA.Status -eq 200 -and $docA.Json.data.version -eq 1) '创建根文档 A 成功'
$docAId = [long]$docA.Json.data.id
$docB = Invoke-Api -Method POST -Path "/api/spaces/$spaceId/docs" -Session $adminSession -Body @{}
$docBId = [long]$docB.Json.data.id
$docC = Invoke-Api -Method POST -Path "/api/spaces/$spaceId/docs" -Session $adminSession -Body @{ parentId = $docAId }
Assert-True ($docC.Status -eq 200 -and $docC.Json.data.parentId -eq $docAId) '在 A 下创建子文档 C 成功'
$docCId = [long]$docC.Json.data.id

$updateA = Invoke-Api -Method PUT -Path "/api/docs/$docAId" -Session $adminSession -Body @{
    title = '架构说明'; content = "第一版正文，关键字 SMOKE$suffix"; version = 1
}
Assert-True ($updateA.Status -eq 200 -and $updateA.Json.data.version -eq 2) '文档 A 更新成功，版本号递增为 2'

$stale = Invoke-Api -Method PUT -Path "/api/docs/$docAId" -Session $adminSession -Body @{
    title = '旧版本覆盖'; content = '不应成功'; version = 1
}
Assert-True ($stale.Status -eq 409 -and $stale.Json.data.currentVersion -eq 2) '使用过期版本号保存返回 409 并携带 currentVersion'

$wrongRange = Invoke-Api -Path "/api/docs/$docAId/versions/99" -Session $adminSession
Assert-True ($wrongRange.Status -eq 404) '查询不存在的版本返回 404'

$rollback = Invoke-Api -Method POST -Path "/api/docs/$docAId/versions/1/rollback" -Session $adminSession
Assert-True ($rollback.Status -eq 200 -and $rollback.Json.data.version -eq 3 -and $rollback.Json.data.title -eq '未命名文档') '回滚到 v1 生成 v3 快照'

$exportDoc = Invoke-Api -Path "/api/docs/$docAId/export" -Session $adminSession
Assert-True ($exportDoc.Status -eq 200 -and $exportDoc.Body.Contains('# 未命名文档')) '导出文档返回 Markdown 内容'

$versionsAfterRollback = Invoke-Api -Path "/api/docs/$docAId/versions" -Session $adminSession
Assert-True ($versionsAfterRollback.Status -eq 200 -and @($versionsAfterRollback.Json.data).Count -eq 3) '版本列表包含创建、编辑、回滚 3 个版本'
$deleteCurrentVersion = Invoke-Api -Method DELETE -Path "/api/docs/$docAId/versions" -Session $adminSession -Body @{ versionNos = @(3) }
Assert-True ($deleteCurrentVersion.Status -eq 400) '删除当前版本返回 400'
$deleteOldVersion = Invoke-Api -Method DELETE -Path "/api/docs/$docAId/versions" -Session $adminSession -Body @{ versionNos = @(2) }
Assert-True ($deleteOldVersion.Status -eq 200 -and $deleteOldVersion.Json.data -eq 1) '管理员删除历史版本 v2 成功'
$versionsAfterDelete = Invoke-Api -Path "/api/docs/$docAId/versions" -Session $adminSession
Assert-True ($versionsAfterDelete.Status -eq 200 -and @($versionsAfterDelete.Json.data).Count -eq 2) '删除后版本列表剩余 2 个版本'

$move1 = Invoke-Api -Method PUT -Path "/api/docs/$docCId/move" -Session $adminSession -Body @{
    parentId = $null; beforeId = $docBId; afterId = $null
}
Assert-True ($move1.Status -eq 200) '将子文档 C 移动到根级排序成功'
$tree1 = Invoke-Api -Path "/api/spaces/$spaceId/docs" -Session $adminSession
$rootIds1 = @($tree1.Json.data | ForEach-Object { [long]$_.id })
$idxC = 0; $idxB = 0
for ($i = 0; $i -lt $rootIds1.Count; $i++) {
    if ($rootIds1[$i] -eq $docCId) { $idxC = $i }
    if ($rootIds1[$i] -eq $docBId) { $idxB = $i }
}
Assert-True ($rootIds1.Count -eq 3 -and $idxC -lt $idxB) '移动后子文档 C 位于 B 之前'

$moveSelf = Invoke-Api -Method PUT -Path "/api/docs/$docAId/move" -Session $adminSession -Body @{
    parentId = $docAId; beforeId = $null; afterId = $null
}
Assert-True ($moveSelf.Status -eq 400) '将文档移动到自身或子孙节点下返回 400'

Write-Host "`n== 5. 只读成员权限边界 ==" -ForegroundColor Cyan
$viewerGet = Invoke-Api -Path "/api/docs/$docAId" -Session $userSession
Assert-True ($viewerGet.Status -eq 200 -and $viewerGet.Json.data.editable -eq $false) 'VIEWER 可查看文档且 editable=false'
$viewerWrite = Invoke-Api -Method PUT -Path "/api/docs/$docAId" -Session $userSession -Body @{
    title = '越权修改'; content = '不应成功'; version = 3
}
Assert-True ($viewerWrite.Status -eq 403) 'VIEWER 更新文档返回 403'
$viewerCreate = Invoke-Api -Method POST -Path "/api/spaces/$spaceId/docs" -Session $userSession -Body @{}
Assert-True ($viewerCreate.Status -eq 403) 'VIEWER 新建文档返回 403'
$viewerComment = Invoke-Api -Method POST -Path "/api/docs/$docAId/comments" -Session $userSession -Body @{ content = '越权评论' }
Assert-True ($viewerComment.Status -eq 403) 'VIEWER 发表评论返回 403'
$viewerDeleteVersions = Invoke-Api -Method DELETE -Path "/api/docs/$docAId/versions" -Session $userSession -Body @{ versionNos = @(1) }
Assert-True ($viewerDeleteVersions.Status -eq 403) 'VIEWER 删除历史版本返回 403'

$tmpFile = Join-Path ([System.IO.Path]::GetTempPath()) "smoke-attachment-$suffix.txt"
Set-Content -LiteralPath $tmpFile -Value "冒烟测试附件 $suffix" -Encoding UTF8
$upload = Invoke-Api -Method POST -Path "/api/docs/$docAId/attachments" -Session $adminSession -Form @{ file = Get-Item -LiteralPath $tmpFile }
Assert-True ($upload.Status -eq 200 -and $upload.Json.data.originalName -eq (Split-Path $tmpFile -Leaf)) '管理员上传附件成功'
$attachmentId = [long]$upload.Json.data.id

$downloadFile = Join-Path ([System.IO.Path]::GetTempPath()) "smoke-download-$suffix.txt"
$viewerDownload = Invoke-Api -Path "/api/attachments/$attachmentId/download" -Session $userSession -OutFile $downloadFile
Assert-True ($viewerDownload.Status -eq 200 -and (Get-Content -LiteralPath $downloadFile -Raw).Contains("冒烟测试附件 $suffix")) 'VIEWER 可下载附件且内容正确'
$viewerDeleteAttach = Invoke-Api -Method DELETE -Path "/api/attachments/$attachmentId" -Session $userSession
Assert-True ($viewerDeleteAttach.Status -eq 403) 'VIEWER 删除附件返回 403'
$anonDownload = Invoke-Api -Path "/api/attachments/$attachmentId/download"
Assert-True ($anonDownload.Status -eq 401) '未登录下载附件返回 401'

Write-Host "`n== 6. 编辑者权限与空间管理边界 ==" -ForegroundColor Cyan
$changeRole = Invoke-Api -Method PUT -Path "/api/spaces/$spaceId/members/$memberId" -Session $adminSession -Body @{ role = 'EDITOR' }
Assert-True ($changeRole.Status -eq 200) '管理员将成员提升为 EDITOR 成功'
$membersAfter = Invoke-Api -Path "/api/spaces/$spaceId/members" -Session $adminSession
Assert-True (@($membersAfter.Json.data | Where-Object { $_.id -eq $memberId -and $_.role -eq 'EDITOR' }).Count -eq 1) '成员列表显示角色已更新为 EDITOR'

$editorUpdate = Invoke-Api -Method PUT -Path "/api/docs/$docAId" -Session $userSession -Body @{
    title = '架构说明'; content = "编辑者追加内容 SMOKE$suffix"; version = 3
}
Assert-True ($editorUpdate.Status -eq 200 -and $editorUpdate.Json.data.version -eq 4) 'EDITOR 可更新文档'
$editorComment = Invoke-Api -Method POST -Path "/api/docs/$docAId/comments" -Session $userSession -Body @{ content = '编辑者评论' }
Assert-True ($editorComment.Status -eq 200) 'EDITOR 可发表评论'
$commentId = [long]$editorComment.Json.data.id
$editorAddMember = Invoke-Api -Method POST -Path "/api/spaces/$spaceId/members" -Session $userSession -Body @{ username = 'admin'; role = 'VIEWER' }
Assert-True ($editorAddMember.Status -eq 403) 'EDITOR 添加成员返回 403'
$editorDeleteSpace = Invoke-Api -Method DELETE -Path "/api/spaces/$spaceId" -Session $userSession
Assert-True ($editorDeleteSpace.Status -eq 403) 'EDITOR 删除空间返回 403'

Write-Host "`n== 7. 搜索与权限隔离 ==" -ForegroundColor Cyan
$searchAdmin = Invoke-Api -Path "/api/search?searchText=SMOKE$suffix" -Session $adminSession
Assert-True ($searchAdmin.Status -eq 200 -and @($searchAdmin.Json.data).Count -ge 1) '管理员按正文关键字搜索命中'
$searchScoped = Invoke-Api -Path "/api/search?searchText=SMOKE$suffix&spaceId=$spaceId" -Session $adminSession
Assert-True ($searchScoped.Status -eq 200 -and @($searchScoped.Json.data | Where-Object { $_.spaceId -ne $spaceId }).Count -eq 0) '带 spaceId 的搜索仅返回该空间文档'
$searchViewer = Invoke-Api -Path "/api/search?searchText=SECRET$suffix" -Session $userSession
Assert-True ($searchViewer.Status -eq 200 -and @($searchViewer.Json.data).Count -eq 0) '普通成员搜索不到未授权空间的文档'
$searchAdminPrivate = Invoke-Api -Path "/api/search?searchText=SECRET$suffix" -Session $adminSession
Assert-True ($searchAdminPrivate.Status -eq 200 -and @($searchAdminPrivate.Json.data).Count -ge 1) '管理员可搜索任意空间文档'

Write-Host "`n== 8. 用户停用与重置密码 ==" -ForegroundColor Cyan
$reset = Invoke-Api -Method PUT -Path "/api/admin/users/$userId/password" -Session $adminSession -Body @{ password = $newPassword }
Assert-True ($reset.Status -eq 200) '管理员重置成员密码成功'
$oldLogin = Invoke-Api -Method POST -Path '/api/auth/login' -Body @{ username = $username; password = $password }
Assert-True ($oldLogin.Status -eq 401) '旧密码登录返回 401'
$newSession = Login $username $newPassword
Assert-True ($null -ne $newSession) '新密码登录成功'

$disable = Invoke-Api -Method PUT -Path "/api/admin/users/$userId/status" -Session $adminSession -Body @{ enabled = $false }
Assert-True ($disable.Status -eq 200) '管理员停用成员成功'
$disabledUse = Invoke-Api -Path '/api/spaces' -Session $newSession
Assert-True ($disabledUse.Status -eq 401) '被停用成员的已有登录态立即失效'
$disabledLogin = Invoke-Api -Method POST -Path '/api/auth/login' -Body @{ username = $username; password = $newPassword }
Assert-True ($disabledLogin.Status -eq 403) '被停用成员重新登录返回 403'
$enable = Invoke-Api -Method PUT -Path "/api/admin/users/$userId/status" -Session $adminSession -Body @{ enabled = $true }
Assert-True ($enable.Status -eq 200) '管理员重新启用成员成功'

Write-Host "`n== 9. 文档子树删除与空间删除 ==" -ForegroundColor Cyan
$delDoc = Invoke-Api -Method DELETE -Path "/api/docs/$docAId" -Session $adminSession
Assert-True ($delDoc.Status -eq 200) '删除文档 A（含子文档）成功'
$deletedGet = Invoke-Api -Path "/api/docs/$docAId" -Session $adminSession
Assert-True ($deletedGet.Status -eq 404) '已删除文档访问返回 404'

$delSpace = Invoke-Api -Method DELETE -Path "/api/spaces/$spaceId" -Session $adminSession
Assert-True ($delSpace.Status -eq 200) '所有者删除空间成功'
$spacesAfter = Invoke-Api -Path '/api/spaces' -Session $adminSession
Assert-True (@($spacesAfter.Json.data | Where-Object { $_.id -eq $spaceId }).Count -eq 0) '空间列表不再包含已删除空间'
$delPrivate = Invoke-Api -Method DELETE -Path "/api/spaces/$privateSpaceId" -Session $adminSession
Assert-True ($delPrivate.Status -eq 200) '清理管理员私有测试空间成功'

Remove-Item -LiteralPath $tmpFile, $downloadFile -Force -ErrorAction SilentlyContinue
Write-Host "`n全部接口冒烟检查通过，共 $script:Passed 项断言。" -ForegroundColor Green