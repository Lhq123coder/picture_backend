# 项目Sa-Token使用指南

## 概述

本项目使用Sa-Token作为权限认证框架，实现基于角色的访问控制(RBAC)和多账号体系管理。支持用户登录、权限校验、会话管理等功能。

## 核心概念

### 1. StpLogic (账号体系)
- `StpLogic` 是Sa-Token的核心类，每个实例管理一类账号
- 项目使用多账号体系：普通用户体系和空间用户体系

### 2. StpUtil vs StpKit
- `StpUtil`: Sa-Token提供的静态工具类，操作默认账号体系
- `StpKit`: 项目自定义的管理器，封装多个StpLogic实例

### 3. 权限体系
- **权限(Permission)**: 具体的操作权限，如`picture:view`、`picture:upload`
- **角色(Role)**: 用户角色，如`viewer`、`editor`、`admin`
- **注解合并**: 支持在同一元素上使用多个权限注解

## 配置和初始化

### SaTokenConfigure.java
```java
@Configuration
public class SaTokenConfigure implements WebMvcConfigurer {

    // 注册拦截器，开启注解式鉴权
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor()).addPathPatterns("/**");
    }

    // 注解合并功能
    @PostConstruct
    public void rewriteSaStrategy() {
        SaAnnotationStrategy.instance.getAnnotation = (element, annotationClass) -> {
            return AnnotatedElementUtils.getMergedAnnotation(element, annotationClass);
        };
    }
}
```

## 多账号体系设计

### StpKit.java
```java
@Component
public class StpKit {
    // 默认账号体系（与StpUtil.stpLogic相同）
    public static final StpLogic DEFAULT = StpUtil.stpLogic;

    // 空间账号体系（主要使用）
    public static final String SPACE_TYPE = "space";
    public static final StpLogic SPACE = new StpLogic(SPACE_TYPE);
}
```

**设计优势**:
- 普通用户和空间用户可独立登录
- 各自维护独立的会话和权限
- 权限计算逻辑相互隔离

## 权限接口实现

### StpInterfaceImpl.java
核心权限加载接口实现：

```java
@Component
public class StpInterfaceImpl implements StpInterface {

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        // 只对space类型的登录进行权限校验
        if (!StpKit.SPACE_TYPE.equals(loginType)) {
            return new ArrayList<>();
        }

        // 复杂的权限计算逻辑...
        // 1. 获取登录用户
        // 2. 根据请求上下文确定操作对象
        // 3. 计算并返回权限列表
    }
}
```

## 权限计算逻辑

### 1. 上下文感知
根据请求路径自动识别操作对象：
- `/api/picture/123` → `pictureId = 123`
- `/api/space/456` → `spaceId = 456`
- `/api/spaceUser/789` → `spaceUserId = 789`

### 2. 权限规则

#### 公共图库
- 任何人可查看
- 仅本人或管理员可编辑/删除

#### 私有空间
- 仅空间所有者或管理员有权限

#### 团队空间
- 根据用户角色获取权限：
  - `viewer`: 仅查看权限
  - `editor`: 查看、上传、编辑、删除权限
  - `admin`: 所有权限 + 成员管理权限

## 登录和会话管理

### 用户登录 (UserServiceImpl.java)
```java
public LoginUserVO userLogin(UserLoginRequest userLoginRequest) {
    // 验证用户名密码...

    // 使用空间账号体系登录
    StpKit.SPACE.login(user.getId());

    // 存储用户信息到Session
    StpKit.SPACE.getSession().set("user", user);

    return loginUserVO;
}
```

### 会话操作
```java
// 获取登录用户ID
Object loginId = StpKit.SPACE.getLoginId();

// 获取用户信息
User user = (User) StpKit.SPACE.getSession().get("user");

// 检查登录状态
boolean isLogin = StpKit.SPACE.isLogin();

// 登出
StpKit.SPACE.logout();
```

## 注解式权限控制

### SaSpaceCheckPermission注解
项目自定义的权限注解：

```java
@SaCheckPermission(type = StpKit.SPACE_TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface SaSpaceCheckPermission {

    // 需要校验的权限码
    String[] value() default {};

    // 验证模式：AND | OR
    SaMode mode() default SaMode.AND;

    // 权限或角色任一满足即可
    String[] orRole() default {};
}
```

### 使用示例
```java
// 基本权限校验
@SaSpaceCheckPermission("picture:view")
public BaseResponse<PictureVO> getPictureById(Long id) {
    // 必须有picture:view权限
}

// 多个权限（AND模式）
@SaSpaceCheckPermission({"picture:view", "picture:edit"})
public void editPicture() {
    // 同时需要view和edit权限
}

// 权限或角色（OR模式）
@SaSpaceCheckPermission(value = "picture:delete", orRole = "admin")
public void deletePicture() {
    // 有delete权限 或 是admin角色都可以
}
```

## 代码中的权限检查

### 手动权限校验
```java
@Controller
public class PictureController {

    // 注解方式
    @SaSpaceCheckPermission("picture:view")
    public BaseResponse<PictureVO> getPictureById(Long id) {
        return ResultUtils.success(pictureService.getPictureById(id));
    }

    // 代码方式
    public BaseResponse<List<PictureVO>> listPictures() {
        // 检查是否有查看权限
        boolean hasPermission = StpKit.SPACE.hasPermission("picture:view");
        ThrowUtils.throwIf(!hasPermission, ErrorCode.NO_AUTH_ERROR);

        return ResultUtils.success(pictureService.listPictures());
    }
}
```

### 服务层权限校验
```java
@Service
public class PictureServiceImpl implements PictureService {

    public boolean hasPermission(Long pictureId, String permission) {
        return StpKit.SPACE.hasPermission(permission);
    }

    public void validatePermission(Long pictureId, String permission) {
        StpKit.SPACE.checkPermission(permission);
    }
}
```

## 权限配置管理

### 配置文件 (spaceUserAuthConfig.json)
```json
{
  "permissions": [
    {"key": "spaceUser:manage", "name": "成员管理"},
    {"key": "picture:view", "name": "查看图片"},
    {"key": "picture:upload", "name": "上传图片"},
    {"key": "picture:edit", "name": "修改图片"},
    {"key": "picture:delete", "name": "删除图片"}
  ],
  "roles": [
    {
      "key": "viewer",
      "name": "浏览者",
      "permissions": ["picture:view"]
    },
    {
      "key": "editor",
      "name": "编辑者",
      "permissions": ["picture:view", "picture:upload", "picture:edit", "picture:delete"]
    },
    {
      "key": "admin",
      "name": "管理员",
      "permissions": ["spaceUser:manage", "picture:view", "picture:upload", "picture:edit", "picture:delete"]
    }
  ]
}
```

### 权限管理器 (SpaceUserAuthManager.java)
```java
@Component
public class SpaceUserAuthManager {

    // 根据角色获取权限列表
    public List<String> getPermissionsByRole(String spaceUserRole) {
        // 从配置文件中查找角色对应的权限
    }

    // 获取用户在空间中的权限
    public List<String> getPermissionList(Space space, User loginUser) {
        // 根据空间类型和用户角色计算权限
    }
}
```

## 高级特性

### 1. 注解合并
支持在同一方法上使用多个相同类型的注解：
```java
@SaSpaceCheckPermission("user:read")
@SaSpaceCheckPermission("user:write")
public void manageUser() {
    // 等效于 @SaSpaceCheckPermission({"user:read", "user:write"})
}
```

### 2. 会话管理
- **Token续期**: 自动延长登录有效期
- **踢人下线**: 强制用户退出
- **会话查询**: 查看在线用户列表

### 3. 权限缓存
- 提高性能，避免重复计算
- 支持分布式缓存

### 4. 二级认证
- 敏感操作需要额外验证
- 支持短信、邮箱等验证方式

## 常见使用模式

### 1. Controller层权限控制
```java
@RestController
@RequestMapping("/api/picture")
public class PictureController {

    @SaSpaceCheckPermission("picture:view")
    @GetMapping("/get")
    public BaseResponse<PictureVO> getPictureById(Long id) {
        return ResultUtils.success(pictureService.getPictureById(id));
    }

    @SaSpaceCheckPermission("picture:upload")
    @PostMapping("/upload")
    public BaseResponse<PictureVO> uploadPicture(MultipartFile file) {
        return ResultUtils.success(pictureService.uploadPicture(file));
    }
}
```

### 2. 服务层权限校验
```java
@Service
public class PictureServiceImpl implements PictureService {

    @Override
    public PictureVO getPictureById(Long id) {
        // 校验权限
        StpKit.SPACE.checkPermission("picture:view");

        Picture picture = pictureMapper.selectById(id);
        return PictureVO.fromEntity(picture);
    }
}
```

### 3. 条件权限检查
```java
public List<PictureVO> listPictures() {
    List<Picture> pictures = pictureMapper.selectList(null);

    // 过滤用户有权限查看的图片
    return pictures.stream()
        .filter(picture -> {
            try {
                StpKit.SPACE.checkPermission("picture:view");
                return true;
            } catch (Exception e) {
                return false;
            }
        })
        .map(PictureVO::fromEntity)
        .collect(Collectors.toList());
}
```

## 最佳实践

### 1. 权限命名规范
- 使用`模块:操作`格式，如`picture:view`、`user:manage`
- 保持一致性和可读性

### 2. 权限校验时机
- **Controller层**: 主要入口权限校验
- **Service层**: 业务逻辑权限校验
- **数据过滤**: 根据权限过滤返回数据

### 3. 异常处理
```java
try {
    StpKit.SPACE.checkPermission("picture:delete");
} catch (NotPermissionException e) {
    throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "没有删除权限");
}
```

### 4. 权限缓存策略
- 频繁使用的权限结果进行缓存
- 用户权限变更时及时清理缓存

## 总结

Sa-Token在本项目中的应用体现了以下优势：

1. **多账号体系**: 支持普通用户和空间用户独立认证
2. **细粒度权限**: 基于角色的权限控制，支持复杂的权限组合
3. **上下文感知**: 根据请求自动识别操作对象和权限范围
4. **易于扩展**: 配置文件化权限管理，便于维护和扩展
5. **注解驱动**: 声明式权限控制，代码简洁

通过Sa-Token，项目实现了企业级的权限管理系统，既满足了基本的登录认证需求，又支持了复杂的多租户权限场景。
