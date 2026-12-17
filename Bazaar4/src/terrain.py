from base import *
import pickle
isle();garden()
pickle.dump((V,pal,keys,rng.getstate()),open('land.dat','wb'))
print(len(pal),np.count_nonzero(V))
