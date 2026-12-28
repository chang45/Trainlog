#!/usr/bin/env python3
"""module-generator: 按 TrainLog 分层规范生成业务模块骨架。

用法: python gen_module.py <模块名> [目标源码根目录]
示例: python gen_module.py BodyTest D:/TrainLog/backend1/TrainLog/src/main/java
"""
import os
import re
import sys
from pathlib import Path

PACKAGE = "org.examplexxx.trainlog"

TEMPLATES = {
    "controller/{Name}Controller.java": """package {pkg}.controller;

import {pkg}.entity.{Name};
import {pkg}.result.Result;
import {pkg}.service.{Name}Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/{lower}")
public class {Name}Controller {{

    private final {Name}Service {lower}Service;

    public {Name}Controller({Name}Service {lower}Service) {{
        this.{lower}Service = {lower}Service;
    }}

    @GetMapping
    public Result<List<{Name}>> list() {{
        return Result.success({lower}Service.list());
    }}
}}
""",
    "service/{Name}Service.java": """package {pkg}.service;

import {pkg}.entity.{Name};

import java.util.List;

/**
 * {Name} 业务接口。
 */
public interface {Name}Service {{

    List<{Name}> list();
}}
""",
    "service/impl/{Name}ServiceImpl.java": """package {pkg}.service.impl;

import {pkg}.entity.{Name};
import {pkg}.mapper.{Name}Mapper;
import {pkg}.context.BaseContext;
import {pkg}.enums.ErrorCode;
import {pkg}.exception.BizException;
import {pkg}.service.{Name}Service;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {Name} 业务实现。
 */
@Service
public class {Name}ServiceImpl implements {Name}Service {{

    private final {Name}Mapper {lower}Mapper;

    public {Name}ServiceImpl({Name}Mapper {lower}Mapper) {{
        this.{lower}Mapper = {lower}Mapper;
    }}

    @Override
    public List<{Name}> list() {{
        Long userId = BaseContext.getCurrentId();
        if (userId == null) throw new BizException(ErrorCode.PLEASE_LOGIN);
        return {lower}Mapper.findByUserId(userId);
    }}
}}
""",
    "mapper/{Name}Mapper.java": """package {pkg}.mapper;

import {pkg}.entity.{Name};

import java.util.List;

/**
 * {Name} 数据访问。SQL 在 resources/mapper/{Name}Mapper.xml。
 */
public interface {Name}Mapper {{

    List<{Name}> findByUserId(@org.apache.ibatis.annotations.Param("userId") Long userId);
}}
""",
    "entity/{Name}.java": """package {pkg}.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * {Name} 实体。
 */
@Data
public class {Name} {{

    private Long id;

    private Long userId;

    private LocalDateTime createdAt;
}}
""",
}

XML_TEMPLATE = """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="{pkg}.mapper.{Name}Mapper">

    <select id="findByUserId" resultType="{pkg}.entity.{Name}">
        SELECT id, user_id, created_at
        FROM {table}
        WHERE user_id = #{{userId}}
        ORDER BY id DESC
    </select>

</mapper>
"""


def camel_to_snake(name):
    out = []
    for i, ch in enumerate(name):
        if ch.isupper() and i > 0:
            out.append("_")
        out.append(ch.lower())
    return "".join(out)


def main():
    if len(sys.argv) < 2:
        print("用法: python gen_module.py <模块名> [源码根目录]")
        sys.exit(1)

    name = sys.argv[1].strip()
    if not re.fullmatch(r"[A-Z][A-Za-z0-9]*", name):
        sys.exit("模块名必须是合法的大驼峰 Java 类名")
    lower = name[0].lower() + name[1:]
    submission = Path(__file__).resolve().parents[3]
    dev = submission.parent / "backend1/TrainLog/src/main/java"
    default_root = dev if dev.is_dir() else submission / "03-源码/backend/src/main/java"
    java_root = sys.argv[2] if len(sys.argv) > 2 else str(default_root)
    pkg_dir = os.path.join(java_root, *PACKAGE.split("."))

    for rel, tpl in TEMPLATES.items():
        path = os.path.join(pkg_dir, rel.format(Name=name))
        os.makedirs(os.path.dirname(path), exist_ok=True)
        content = tpl.format(pkg=PACKAGE, Name=name, lower=lower)
        if os.path.exists(path):
            print(f"[SKIP] 已存在: {path}")
            continue
        with open(path, "w", encoding="utf-8") as f:
            f.write(content)
        print(f"[OK] {path}")

    xml_dir = os.path.join(os.path.dirname(java_root), "resources", "mapper")
    os.makedirs(xml_dir, exist_ok=True)
    xml_path = os.path.join(xml_dir, f"{name}Mapper.xml")
    if not os.path.exists(xml_path):
        with open(xml_path, "w", encoding="utf-8") as f:
            f.write(XML_TEMPLATE.format(pkg=PACKAGE, Name=name, table=camel_to_snake(name)))
        print(f"[OK] {xml_path}")

    print("\n下一步: 补充字段、SQL、ErrorCode，然后运行 check-layering.py")


if __name__ == "__main__":
    main()
