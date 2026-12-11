package com.rxhttp.compiler

private val packageName = ThreadLocal.withInitial { defaultPackageName }
private val ksp2 = ThreadLocal.withInitial { false }
private val multiplatform = ThreadLocal.withInitial { false }

var rxHttpPackage: String
    get() = packageName.get()
    set(value) = packageName.set(value)

var isKps2: Boolean
    get() = ksp2.get()
    set(value) = ksp2.set(value)

var commonSources: Boolean
    get() = multiplatform.get()
    set(value) = multiplatform.set(value)
