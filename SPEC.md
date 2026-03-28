# 电子书阅读APP - 项目规范

## 1. 项目概述

- **项目名称**: BookReader
- **项目类型**: Android 原生应用 (Kotlin)
- **核心功能**: 支持多格式电子书阅读的本地阅读器，具备局域网远程上传功能
- **目标用户**: 安卓设备用户，需要阅读多种格式电子书的读者

## 2. 技术架构

### 2.1 技术栈
- **语言**: Kotlin 1.9.x
- **最低SDK**: Android API 26 (Android 8.0)
- **目标SDK**: Android API 34 (Android 14)
- **架构模式**: MVVM + Clean Architecture
- **依赖注入**: Hilt (仅用于核心模块)
- **异步处理**: Kotlin Coroutines + Flow
- **本地数据库**: Room (仅用于书架书籍元数据存储)
- **UI框架**: Jetpack Compose + Material Design 3

### 2.2 核心依赖库
| 库名 | 用途 | 版本 |
|------|------|------|
| Jetpack Compose BOM | UI框架 | 2024.02.00 |
| Room | 数据库 | 2.6.1 |
| Hilt | 依赖注入 | 2.50 |
| Coroutines | 异步 | 1.7.3 |
| Jsoup | EPUB/HTML解析 | 1.17.2 |
| iText7 | PDF解析 | 7.2.5 |
| nan NaPDF | PDF渲染(轻量) | - |
| OpenPDF | PDF解析(备选) | 1.3.30 |
| Swietlana | DJVU解析 | - |
| CDL城下 | PDG/CAJ解析 | - |

### 2.3 项目结构
```
app/
├── src/main/
│   ├── java/com/bookreader/
│   │   ├── data/           # 数据层
│   │   │   ├── local/      # 本地存储
│   │   │   ├── parser/     # 格式解析
│   │   │   └── repository/ # 仓库实现
│   │   ├── domain/         # 领域层
│   │   │   ├── model/      # 领域模型
│   │   │   ├── repository/ # 仓库接口
│   │   │   └── usecase/    # 用例
│   │   ├── presentation/   # 表现层
│   │   │   ├── ui/         # Compose界面
│   │   │   └── viewmodel/  # ViewModel
│   │   ├── service/        # HTTP服务
│   │   └── di/             # 依赖注入
│   └── res/
└── build.gradle.kts
```

## 3. 功能规范

### 3.1 书籍管理

#### 3.1.1 本地导入
- **支持格式**: EPUB, TXT, PDF, MOBI, AZW3, DJVU, PDG, CAJ
- **导入方式**: 通过系统文件管理器选择 (ACTION_OPEN_DOCUMENT)
- **自动解析**: 导入后自动解析书籍元数据
  - 书名: 从文件名或元数据提取
  - 作者: 从元数据提取，无则显示"未知作者"
  - 封面: 从元数据或生成默认封面
  - 简介: 从元数据提取
- **存储位置**: 书籍文件复制到应用私有目录

#### 3.1.2 局域网远程上传
- **启动方式**: APP启动时自动启动HTTP服务
- **服务地址**: 显示 `http://<本机IP>:8080`
- **上传界面**: 简洁网页，支持拖拽上传
- **进度提示**: 显示上传进度百分比
- **自动同步**: 上传完成后自动刷新书架
- **格式支持**: 与本地导入格式一致

#### 3.1.3 书架功能
- **视图模式**: 网格视图 / 列表视图 切换
- **搜索功能**: 按书名/作者搜索
- **书籍操作**:
  - 长按弹出操作菜单 (删除)
  - 拖拽排序 (拖拽手柄)
  - 点击进入阅读
- **数据持久化**: 书架排序和设置本地存储

### 3.2 阅读功能

#### 3.2.1 阅读器核心
- **渲染引擎**: WebView (EPUB/TXT) / PDF.js (PDF) / 原生渲染
- **翻页模式**: 仿真翻页 / 无动画翻页
- **进度保存**: 自动保存阅读位置
- **目录导航**: 支持章节目录跳转

#### 3.2.2 阅读设置
- **字体大小**: 12sp - 32sp 调节
- **字体样式**: 系统默认字体
- **背景模式**: 白色 / 米黄 / 深色
- **行间距**: 1.0x / 1.25x / 1.5x / 2.0x
- **页边距**: 窄 / 中 / 宽

### 3.3 界面与交互

#### 3.3.1 整体UI
- **设计规范**: Material Design 3
- **配色方案**: 
  - 主色: 柔和蓝 (#5C6BC0)
  - 背景: 浅灰 (#FAFAFA)
  - 文字: 深灰 (#212121)
- **导航方式**: 底部导航栏 (书架/设置)
- **状态栏**: 白色/深色适配

#### 3.3.2 动画交互
- **页面切换**: 300ms ease-in-out
- **列表动画**: item淡入 200ms
- **拖拽反馈**: 轻微缩放 + 阴影

### 3.4 技术要求

#### 3.4.1 性能指标
- **冷启动**: < 2秒
- **内存占用**: < 150MB (阅读时)
- **电量消耗**: 后台零消耗

#### 3.4.2 权限申请
- **存储权限**: READ_EXTERNAL_STORAGE / READ_MEDIA_IMAGES (Android 13+)
- **网络权限**: INTERNET (仅用于局域网传输)

### 3.5 额外要求

#### 3.5.1 隐私政策
- **数据存储**: 仅本地存储
- **网络连接**: 不联网，不上传数据
- **无广告**: 零广告植入

## 4. 模块设计

### 4.1 数据层
- `BookEntity`: 书籍实体
- `BookMetadata`: 元数据结构
- `LocalBookRepository`: 本地书籍仓库
- `EpubParser`: EPUB解析器
- `TxtParser`: TXT解析器
- `PdfParser`: PDF解析器

### 4.2 领域层
- `Book`: 书籍领域模型
- `BookRepository`: 仓库接口
- `ImportBookUseCase`: 导入书籍用例
- `SearchBookUseCase`: 搜索书籍用例

### 4.3 表现层
- `BookshelfScreen`: 书架界面
- `ReaderScreen`: 阅读器界面
- `SettingsScreen`: 设置界面
- `BookshelfViewModel`: 书架ViewModel
- `ReaderViewModel`: 阅读器ViewModel

### 4.4 服务层
- `HttpUploadService`: HTTP上传服务
- `FileReceiver`: 文件接收处理器

## 5. 数据模型

### 5.1 Book Entity
```
Book {
    id: Long (主键)
    title: String (书名)
    author: String (作者)
    coverPath: String? (封面路径)
    filePath: String (文件路径)
    format: BookFormat (格式枚举)
    description: String? (简介)
    totalPages: Int (总页数/章节数)
    currentPosition: Int (当前位置)
    lastReadTime: Long (最后阅读时间)
    addedTime: Long (添加时间)
    sortOrder: Int (排序序号)
}
```

### 5.2 BookFormat Enum
```
EPUB, TXT, PDF, MOBI, AZW3, DJVU, PDG, CAJ
```

## 6. 验收标准

1. ✅ 可成功导入EPUB、TXT、PDF格式书籍
2. ✅ 书架支持网格/列表视图切换
3. ✅ 搜索功能按书名/作者搜索正常
4. ✅ 局域网上传页面可访问和上传
5. ✅ 阅读器可正常翻页和保存进度
6. ✅ 设置项可调整字体、背景等
7. ✅ APP冷启动时间 < 2秒
8. ✅ 内存占用 < 150MB
9. ✅ 无广告，权限仅存储和网络
