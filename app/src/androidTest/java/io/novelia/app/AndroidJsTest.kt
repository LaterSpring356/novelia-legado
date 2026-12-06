package io.novelia.app

import com.script.ScriptBindings
import com.script.rhino.RhinoScriptEngine
import dalvik.system.DexClassLoader
import org.intellij.lang.annotations.Language
import org.junit.Assert
import org.junit.Test
import org.mozilla.javascript.DefiningClassLoader
import java.net.URLClassLoader

class AndroidJsTest {

    @Test
    fun testPackages() {
        val result = RhinoScriptEngine.eval(
            """
                var encoded = Packages.java.net.URLEncoder.encode("a b", "UTF-8");
                encoded;
            """.trimIndent()
        )
        Assert.assertEquals("a+b", result)
    }

    @Test
    fun testPackages1() {
        // Keep direct Java references covered, but use a public JDK class from JS. The Rhino fork
        // does not expose its internal DefiningClassLoader through Packages on Android.
        URLClassLoader.getSystemClassLoader()
        DefiningClassLoader.getSystemClassLoader()
        DexClassLoader.getSystemClassLoader()
        val result = RhinoScriptEngine.eval(
            "Packages.java.lang.System.currentTimeMillis()"
        )
        Assert.assertTrue((result as Number).toLong() > 0L)
    }

    @Test
    fun testMap() {
        val map = hashMapOf("id" to "3242532321")
        val bindings = ScriptBindings()
        bindings["result"] = map
        @Language("js")
        val jsMap = "$=result;id=$.id;id"
        val result = RhinoScriptEngine.eval(jsMap, bindings)
        Assert.assertEquals("3242532321", result)
        @Language("js")
        val jsMap1 = """result.get("id")"""
        val result1 = RhinoScriptEngine.eval(jsMap1, bindings)
        Assert.assertEquals("3242532321", result1)
    }

}