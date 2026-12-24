package com.teamdocs.bootstrap;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.teamdocs.doc.entity.Doc;
import com.teamdocs.doc.entity.DocVersion;
import com.teamdocs.doc.mapper.DocMapper;
import com.teamdocs.doc.mapper.DocVersionMapper;
import com.teamdocs.space.entity.Space;
import com.teamdocs.space.entity.SpaceMember;
import com.teamdocs.space.mapper.SpaceMapper;
import com.teamdocs.space.mapper.SpaceMemberMapper;
import com.teamdocs.user.entity.AppUser;
import com.teamdocs.user.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
public class BootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapRunner.class);

    private final UserMapper userMapper;
    private final SpaceMapper spaceMapper;
    private final SpaceMemberMapper memberMapper;
    private final DocMapper docMapper;
    private final DocVersionMapper versionMapper;
    private final PasswordEncoder passwordEncoder;
    private final String adminUsername;
    private final String adminPassword;
    private final String adminDisplayName;

    public BootstrapRunner(UserMapper userMapper, SpaceMapper spaceMapper, SpaceMemberMapper memberMapper,
                           DocMapper docMapper, DocVersionMapper versionMapper, PasswordEncoder passwordEncoder,
                           @Value("${app.admin.username}") String adminUsername,
                           @Value("${app.admin.password}") String adminPassword,
                           @Value("${app.admin.display-name}") String adminDisplayName) {
        this.userMapper = userMapper;
        this.spaceMapper = spaceMapper;
        this.memberMapper = memberMapper;
        this.docMapper = docMapper;
        this.versionMapper = versionMapper;
        this.passwordEncoder = passwordEncoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.adminDisplayName = adminDisplayName;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(String... args) {
        AppUser admin = ensureAdmin();
        if (admin == null) {
            return;
        }
        Long spaceCount = spaceMapper.selectCount(null);
        if (spaceCount != null && spaceCount > 0) {
            return;
        }
        seedWelcomeSpace(admin);
    }

    private AppUser ensureAdmin() {
        Long userCount = userMapper.selectCount(null);
        if (userCount != null && userCount > 0) {
            return userMapper.selectOne(Wrappers.<AppUser>lambdaQuery()
                    .eq(AppUser::getSystemRole, "ADMIN").orderByAsc(AppUser::getId).last("LIMIT 1"));
        }
        LocalDateTime now = LocalDateTime.now();
        AppUser admin = new AppUser();
        admin.setUsername(adminUsername);
        admin.setDisplayName(adminDisplayName);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setSystemRole("ADMIN");
        admin.setStatus(1);
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        userMapper.insert(admin);
        log.info("Initial admin account created: {}", adminUsername);
        return admin;
    }

    private void seedWelcomeSpace(AppUser admin) {
        LocalDateTime now = LocalDateTime.now();
        Space space = new Space();
        space.setName("欢迎使用青简");
        space.setDescription("团队知识库从这里开始。你可以创建自己的空间，也可以直接在这里体验文档协作。");
        space.setOwnerId(admin.getId());
        space.setCreatedAt(now);
        space.setUpdatedAt(now);
        spaceMapper.insert(space);

        SpaceMember owner = new SpaceMember();
        owner.setSpaceId(space.getId());
        owner.setUserId(admin.getId());
        owner.setRole("OWNER");
        owner.setCreatedAt(now);
        memberMapper.insert(owner);

        Doc welcome = insertDoc(space.getId(), null, "欢迎使用青简", welcomeContent(), 1024, admin.getId(), now);
        insertDoc(space.getId(), welcome.getId(), "格式与协作速查", markdownContent(), 1024, admin.getId(), now);
        insertDoc(space.getId(), welcome.getId(), "版本、评论与附件", collaborationContent(), 2048, admin.getId(), now);
        log.info("Welcome space seeded: {}", space.getName());
    }

    private Doc insertDoc(Long spaceId, Long parentId, String title, String content, int sortOrder,
                          Long userId, LocalDateTime now) {
        Doc doc = new Doc();
        doc.setSpaceId(spaceId);
        doc.setParentId(parentId);
        doc.setTitle(title);
        doc.setContent(content);
        doc.setSortOrder(sortOrder);
        doc.setVersion(1);
        doc.setCreatedBy(userId);
        doc.setUpdatedBy(userId);
        doc.setCreatedAt(now);
        doc.setUpdatedAt(now);
        doc.setDeleted(0);
        docMapper.insert(doc);

        DocVersion version = new DocVersion();
        version.setDocId(doc.getId());
        version.setVersionNo(1);
        version.setTitle(title);
        version.setContent(content);
        version.setChangeType("CREATE");
        version.setChangeNote("创建文档");
        version.setCreatedBy(userId);
        version.setCreatedAt(now);
        versionMapper.insert(version);
        return doc;
    }

    private String welcomeContent() {
        return """
                青简是一个**轻量级、可私有化部署的团队文档平台**。所有数据都保存在你自己的服务器上，适合小团队沉淀产品文档、技术方案、会议纪要和知识库。

                ## 你可以在这里做什么

                - **多级文档与文件夹**：可以在空间下新建文件夹和子文件夹归类内容，文档也可以嵌套文档，支持拖动调整层级与顺序
                - **所见即所得在线编辑**：像用在线文档一样直接排版标题、列表、表格与图片，停止输入后自动保存
                - **文档目录**：左侧「目录」自动汇总正文标题，点击即可跳转到对应章节
                - **版本历史与回滚**：每次保存都会留下快照，可以随时对比差异并回滚
                - **评论与附件**：选中正文片段即可评论，评论会显示评论人、评论时间和引用片段；也可以上传图片与文件并插入正文
                - **全站搜索**：按标题和正文搜索你有权限访问的文档
                - **空间权限**：每个空间可设置所有者、编辑者、只读成员三种角色

                ## 三步开始协作

                1. 管理员在左下角头像菜单进入「用户管理」，为团队成员创建账号
                2. 在左侧点击「新建空间」，或进入空间后打开「成员管理」添加成员
                3. 点击文档区右上角的文件夹图标新建文件夹，或点击「+」创建第一篇文档，开始写作

                > 小提示：试试左侧文档树的拖拽排序、在左侧「目录」中快速跳转章节，以及在任意页面按 `Ctrl + K` 唤起搜索。
                """;
    }

    private String markdownContent() {
        return """
                ## 常用格式

                在正文中选中文字，就可以用上方工具栏设置格式，标题、列表、表格和代码块都可以直接编辑。

                - 标题 1 到标题 4 会自动进入左侧「目录」
                - 支持加粗、斜体、删除线、行内代码、引用与分割线
                - 插入链接、图片和文件都会保存在当前文档中

                ## 表格

                | 角色 | 查看文档 | 编辑文档 | 管理成员 |
                | --- | --- | --- | --- |
                | 所有者 OWNER | 是 | 是 | 是 |
                | 编辑者 EDITOR | 是 | 是 | 否 |
                | 只读成员 VIEWER | 是 | 否 | 否 |

                ## 任务清单

                - [x] 创建空间并邀请成员
                - [ ] 写下第一篇团队文档
                - [ ] 在评论区留下第一条反馈

                ## 代码块

                点击工具栏的「{ }」可以插入代码块，适合记录命令、配置和接口示例。

                ```java
                @Transactional(rollbackFor = Exception.class)
                public void save() {
                    // 自动保存会带着版本号提交，避免覆盖他人的修改
                }
                ```
                """;
    }

    private String collaborationContent() {
        return """
                ## 自动保存与版本历史

                编辑文档时，顶部会实时显示「保存中 / 已保存」。每次保存都会生成一个不可变的历史版本。

                点击顶部工具栏的「历史版本」，可以：

                1. 查看每个版本的作者、时间和变更类型
                2. 对比历史版本与当前内容的行级差异
                3. 一键回滚到任意历史版本（回滚本身也会生成新版本，不会丢失记录）

                如果两位成员同时编辑同一篇文档，后保存的一方会收到冲突提示，可以重新加载最新内容，或用自己的版本覆盖。

                ## 评论

                在正文中选中一段文字，点击浮出的「评论」按钮，可以针对选中内容发表评论；也可以点击「评论」打开右侧面板，对整篇文档发表评论。每条评论都会显示评论人、评论时间和引用的选中内容，点击正文中的高亮文字或评论里的引用片段可以互相定位。评论作者、空间所有者可以删除评论。

                ## 附件

                点击「附件」打开右侧面板，上传图片、PDF、Office 文档或压缩包。图片会自动插入到正文光标处，其他文件会以链接形式插入，也可以稍后在附件列表中点击「插入正文」。

                > 单个附件默认上限为 10 MB，可通过环境变量 `MAX_FILE_SIZE` 调整。
                """;
    }
}