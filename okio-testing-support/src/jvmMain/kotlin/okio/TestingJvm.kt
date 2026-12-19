/*
 * Copyright (C) 2021 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package okio

import java.io.File

actual fun isBrowser() = false

actual fun getEnv(name: String): String? = System.getenv(name)

fun File.newFile(): File = File.createTempFile("tmp_file", null, this)

actual val platformSupportsFileCreationTimeChange: Boolean
  get() = !System.getProperty("os.name").lowercase().let { it.contains("linux") || it.contains("windows") }
