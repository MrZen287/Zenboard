package vn.labansung

object ReleaseVersion {
 private val pattern=Regex("""[vV]?(\d{1,8})\.(\d{1,8})\.(\d{1,8})""")
 private fun parts(s:String)=requireNotNull(pattern.matchEntire(s)).groupValues.drop(1).map{it.toInt()}
 fun compare(remote:String,local:String):Int{
  val a=parts(remote);val b=parts(local)
  for(i in a.indices)if(a[i]!=b[i])return a[i].compareTo(b[i])
  return 0
 }
}
