package com.example.accesscontrol.application.port

import com.example.accesscontrol.domain.Resource
import com.example.accesscontrol.domain.ResourcePath

interface ResourceRepository {
    /** null, если ресурса с таким путём нет. */
    fun find(path: ResourcePath): Resource?
}
