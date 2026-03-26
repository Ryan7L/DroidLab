package com.ryan.wanandroid.model.mapper

import com.ryan.wanandroid.model.dto.BookDto
import com.ryan.wanandroid.model.entity.BookEntity
import com.ryan.wanandroid.model.model.BookModel

fun BookDto.toModel() = BookModel(
    id = id,
    cover = cover,
    author = author,
    name = name,
    desc = desc,
    license = license,
    licenseLink = licenseLink
)

fun BookEntity.toModel() = BookModel(
    id = id,
    cover = cover,
    author = author,
    name = name,
    desc = desc,
    license = license,
    licenseLink = licenseLink
)

fun BookDto.toEntity() = BookEntity(
    id = id,
    cover = cover,
    author = author,
    name = name,
    desc = desc,
    license = license,
    licenseLink = licenseLink
)