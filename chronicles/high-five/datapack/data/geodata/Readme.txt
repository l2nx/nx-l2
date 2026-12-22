##############################################
GEODATA COMPENDIUM
##############################################

Comprehensive guide for geodata.

How to configure it
	a - Prerequisites
	b - Make it work

##############################################
How to configure it
##############################################

----------------------------------------------
a - Prerequisites
----------------------------------------------

* The geodata lies in direct memory, not in the heap: a full set of files takes about 760 MB of the 1 GB that the start
  script allows (-XX:MaxDirectMemorySize). If your files need more, the server does not start and says how much.

----------------------------------------------
b - Make it work
----------------------------------------------

To make geodata work:
* unpack your geodata files into "/data/geodata" folder (or any other folder)
